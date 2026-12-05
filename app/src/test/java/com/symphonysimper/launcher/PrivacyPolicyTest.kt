package com.symphonysimper.launcher

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class PrivacyPolicyTest {
    @Test fun namesEveryPermission() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val policy = File("../PRIVACY.md").readText()
        val permissions = Regex("""uses-permission\s+android:name="android\.permission\.(\w+)"""").findAll(manifest).map { it.groupValues[1] }.toList()
        assertEquals(emptyList<String>(), permissions.filterNot { "`$it`" in policy })
    }
}
