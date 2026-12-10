package com.symphonysimper.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalcTest {
    @Test fun precedence() {
        assertEquals("14", calculate("2+3*4"))
        assertEquals("20", calculate("(2 + 3) * 4"))
        assertEquals("512", calculate("2^3^2"))
    }

    @Test fun powerBeforeMinus() {
        assertEquals("-4", calculate("-2^2"))
        assertEquals("4", calculate("(-2)^2"))
        assertEquals("0.5", calculate("2^-1"))
        assertEquals("-6", calculate("2*-3"))
    }

    @Test fun timesAndDivideSigns() {
        assertEquals("12", calculate("3 x 4"))
        assertEquals("12", calculate("3×4"))
        assertEquals("2.5", calculate("10 ÷ 4"))
    }

    @Test fun signsAndDecimals() {
        assertEquals("-3", calculate("-5 + 2"))
        assertEquals("0.3", calculate("0.1+0.2"))
    }

    @Test fun notMath() {
        assertNull(calculate("42"))
        assertNull(calculate("-42"))
        assertNull(calculate("hello"))
        assertNull(calculate("2 +"))
        assertNull(calculate("1/0"))
    }
}
