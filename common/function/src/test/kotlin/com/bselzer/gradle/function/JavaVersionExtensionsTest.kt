package com.bselzer.gradle.function

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.gradle.api.JavaVersion

class JavaVersionExtensionsTest {
    /** Verifies that legacy and modern Java versions convert to their expected numeric strings. */
    @Test
    fun toNumericString_convertsLegacyAndModernVersions() {
        // Act
        val legacy1_1 = JavaVersion.VERSION_1_1.toNumericString()
        val legacy1_8 = JavaVersion.VERSION_1_8.toNumericString()
        val version9 = JavaVersion.VERSION_1_9.toNumericString()
        val version10 = JavaVersion.VERSION_1_10.toNumericString()
        val version11 = JavaVersion.VERSION_11.toNumericString()
        val version17 = JavaVersion.VERSION_17.toNumericString()
        val version21 = JavaVersion.VERSION_21.toNumericString()
        val version30 = JavaVersion.VERSION_30.toNumericString()

        // Assert
        assertEquals("1.1", legacy1_1)
        assertEquals("1.8", legacy1_8)
        assertEquals("9", version9)
        assertEquals("10", version10)
        assertEquals("11", version11)
        assertEquals("17", version17)
        assertEquals("21", version21)
        assertEquals("30", version30)
    }

    /** Verifies that converting VERSION_HIGHER to a numeric string throws. */
    @Test
    fun toNumericString_throwsForVersionHigher() {
        // Act and Assert
        assertFailsWith<UnsupportedOperationException> { JavaVersion.VERSION_HIGHER.toNumericString() }
    }

    /** Verifies that versions 9 and above convert to integers. */
    @Test
    fun toInt_convertsVersions9AndAbove() {
        // Act
        val version9 = JavaVersion.VERSION_1_9.toInt()
        val version10 = JavaVersion.VERSION_1_10.toInt()
        val version17 = JavaVersion.VERSION_17.toInt()
        val version21 = JavaVersion.VERSION_21.toInt()
        val version30 = JavaVersion.VERSION_30.toInt()

        // Assert
        assertEquals(9, version9)
        assertEquals(10, version10)
        assertEquals(17, version17)
        assertEquals(21, version21)
        assertEquals(30, version30)
    }

    /** Verifies that legacy versions and VERSION_HIGHER cannot convert to integers. */
    @Test
    fun toInt_throwsForLegacyVersionsAndVersionHigher() {
        // Act and Assert
        for (version in JavaVersion.values()) {
            val isSupportedModern = version in listOf(JavaVersion.VERSION_1_9, JavaVersion.VERSION_1_10)
            val isLegacy = version.ordinal <= JavaVersion.VERSION_1_10.ordinal && !isSupportedModern
            if (isLegacy) {
                assertFailsWith<UnsupportedOperationException> { version.toInt() }
            } else if (version != JavaVersion.VERSION_HIGHER) {
                assertEquals(version.toNumericString().toInt(), version.toInt())
            }
        }
        assertFailsWith<UnsupportedOperationException> { JavaVersion.VERSION_HIGHER.toInt() }
    }

    /** Verifies that strings with the enum suffix parse to Java versions. */
    @Test
    fun toJavaVersion_parsesEnumSuffixStrings() {
        // Act
        val version1_8 = "1_8".toJavaVersion()
        val version11 = "11".toJavaVersion()
        val version21 = "21".toJavaVersion()

        // Assert
        assertEquals(JavaVersion.VERSION_1_8, version1_8)
        assertEquals(JavaVersion.VERSION_11, version11)
        assertEquals(JavaVersion.VERSION_21, version21)
        assertFailsWith<IllegalArgumentException> { "1.8".toJavaVersion() }
    }
}
