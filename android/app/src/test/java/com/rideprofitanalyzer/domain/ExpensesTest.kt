package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.data.model.Expense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpensesTest {

    private fun expense(amount: Double, category: String) =
        Expense(amountLkr = amount, category = category, capturedAtMillis = 0L)

    @Test
    fun `amounts are parsed from what the driver types`() {
        assertEquals(3500.0, Expenses.parseAmount("3500")!!, 1e-9)
        assertEquals(3500.0, Expenses.parseAmount("3,500")!!, 1e-9)
        assertEquals(125.5, Expenses.parseAmount("125.5")!!, 1e-9)
    }

    @Test
    fun `zero, negative, blank and nonsense amounts are rejected`() {
        assertNull(Expenses.parseAmount("0"))
        assertNull(Expenses.parseAmount("-50"))
        assertNull(Expenses.parseAmount(""))
        assertNull(Expenses.parseAmount("abc"))
        assertNull(Expenses.parseAmount("2000000"))
    }

    @Test
    fun `summary totals and splits by category`() {
        val summary = Expenses.summarize(
            listOf(expense(3000.0, "FUEL"), expense(500.0, "FOOD"), expense(2000.0, "FUEL")),
        )
        assertEquals(5500.0, summary.totalLkr, 1e-9)
        assertEquals(3, summary.count)
        assertEquals(5000.0, summary.byCategory[ExpenseCategory.FUEL]!!, 1e-9)
        assertEquals(500.0, summary.byCategory[ExpenseCategory.FOOD]!!, 1e-9)
        assertEquals(0.0, summary.byCategory[ExpenseCategory.SERVICE]!!, 1e-9)
    }

    @Test
    fun `every category is present even with no expenses`() {
        val summary = Expenses.summarize(emptyList())
        assertEquals(0.0, summary.totalLkr, 1e-9)
        assertEquals(ExpenseCategory.entries.size, summary.byCategory.size)
    }

    @Test
    fun `an unknown stored category counts as other`() {
        val summary = Expenses.summarize(listOf(expense(100.0, "FROM_THE_FUTURE")))
        assertEquals(100.0, summary.byCategory[ExpenseCategory.OTHER]!!, 1e-9)
    }

    @Test
    fun `fuel and service are not subtracted again from the ride profit`() {
        val summary = Expenses.summarize(
            listOf(expense(3000.0, "FUEL"), expense(1000.0, "SERVICE"), expense(500.0, "FOOD"), expense(200.0, "FEES")),
        )
        assertEquals(700.0, Expenses.extraExpensesLkr(summary), 1e-9)
        assertEquals(9300.0, Expenses.profitAfterExpenses(10_000.0, summary), 1e-9)
    }

    @Test
    fun `profit after expenses can be negative`() {
        val summary = Expenses.summarize(listOf(expense(1500.0, "OTHER")))
        assertEquals(-500.0, Expenses.profitAfterExpenses(1_000.0, summary), 1e-9)
    }
}
