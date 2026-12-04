package com.symphonysimper.launcher.lint

import com.android.tools.lint.detector.api.JavaContext
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiWhiteSpace
import org.jetbrains.kotlin.lexer.KtTokens.EOL_COMMENT
import org.jetbrains.kotlin.psi.KtFile

const val MAX_COMMENT_WORDS = 20

class CommentDetector : KotlinFileDetector() {
    override fun check(context: JavaContext, file: KtFile) {
        for (comment in comments(file)) {
            val text = comment.joinToString("\n") { it.text }
            if (sentences(text).any { it.words() > MAX_COMMENT_WORDS }) context.report(LongCommentSentence, comment.first())
        }
    }
}

private val MARKER = Regex("^\\s*(/\\*+|\\*+/|\\*|//+)")
private val PARAGRAPH_BREAK = Regex("\n{2,}")
private val SENTENCE_END = Regex("(?<=[.!?])\\s+")
private val SPACE = Regex("\\s+")

private fun comments(file: KtFile): List<List<PsiComment>> {
    val runs = mutableListOf<MutableList<PsiComment>>()
    for (comment in file.all<PsiComment>().sortedBy { it.textOffset }) {
        val run = runs.lastOrNull()
        if (run != null && comment.continues(run.last())) run += comment else runs += mutableListOf(comment)
    }
    return runs
}

private fun PsiComment.continues(previous: PsiComment): Boolean {
    val gap = previous.nextSibling
    return tokenType == EOL_COMMENT && previous.tokenType == EOL_COMMENT &&
        gap is PsiWhiteSpace && gap.text.count { it == '\n' } == 1 && gap.nextSibling == this
}

private fun sentences(comment: String) = comment.lines()
    .joinToString("\n") { prose(it) }
    .split(PARAGRAPH_BREAK)
    .flatMap { it.replace('\n', ' ').split(SENTENCE_END) }

private fun prose(line: String) = MARKER.replace(line, "").removeSuffix("*/").let { if (it.startsWith("  ")) "" else it.trim() }

private fun String.words() = split(SPACE).count { it.isNotEmpty() }
