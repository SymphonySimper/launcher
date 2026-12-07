package com.symphonysimper.launcher.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API

class Registry : IssueRegistry() {
    override val issues = listOf(
        HardcodedColor,
        SharpShape,
        TextWeight,
        SoftwareBitmap,
        Toast,
        ActivityEdgeToEdge,
        RawBottomSheet,
        RawFade,
        RawAppIcon,
        RawColorRole,
        UnfadedScroll,
        ListenerInEffect,
        Polling,
        LiteralTouchSize,
        LiteralElevation,
        NullableBoolean,
        LongCommentSentence,
        UnusedParameter,
    )
    override val api = CURRENT_API
    override val vendor = Vendor(vendorName = "launcher")
}
