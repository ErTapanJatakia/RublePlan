package com.rubleplan.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class MoneyAmountTest {
    @Test
    fun decimalAmountConvertsToIntegerMinorUnits() {
        val minor = BigDecimal("1234.56")
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
        assertEquals(123456L, minor)
    }

    @Test
    fun fractionalKopecksRoundToNearestKopeck() {
        val minor = BigDecimal("10.125")
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
        assertEquals(1013L, minor)
    }

    @Test
    fun zeroAndNegativeAmountsAreNotValid() {
        assertEquals(false, BigDecimal("0.00") > BigDecimal.ZERO)
        assertEquals(false, BigDecimal("-1.00") > BigDecimal.ZERO)
    }
}
