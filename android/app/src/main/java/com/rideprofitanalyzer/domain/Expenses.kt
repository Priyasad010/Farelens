package com.rideprofitanalyzer.domain

import com.rideprofitanalyzer.data.model.Expense

/** What an expense was for. Stored by name, so never rename a value. */
enum class ExpenseCategory {
    FUEL,
    SERVICE,
    FOOD,
    FEES,
    OTHER,
    ;

    companion object {
        /** A stored name back to a category; anything unknown (e.g. from a newer app) counts as OTHER. */
        fun fromName(name: String?): ExpenseCategory = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

/** The expenses of a period: the total, the split by category and how many entries. */
data class ExpenseSummary(
    val totalLkr: Double,
    /** Every category is present, with 0 when there is none. */
    val byCategory: Map<ExpenseCategory, Double>,
    val count: Int,
)

/** Pure rules for the expense tracker (Pro). */
object Expenses {
    const val MAX_AMOUNT_LKR = 1_000_000.0
    const val MAX_NOTE_LENGTH = 60

    /**
     * An amount typed by the driver: digits with an optional decimal part, a "5,000" thousands
     * comma allowed. Must be above zero. Null if it is not a usable amount.
     */
    fun parseAmount(text: String): Double? {
        val value = BigRide.parseLimit(text) ?: return null
        return value.takeIf { it > 0.0 && it <= MAX_AMOUNT_LKR }
    }

    fun summarize(expenses: List<Expense>): ExpenseSummary {
        val byCategory = ExpenseCategory.entries.associateWith { 0.0 }.toMutableMap()
        for (expense in expenses) {
            val category = ExpenseCategory.fromName(expense.category)
            byCategory[category] = (byCategory[category] ?: 0.0) + expense.amountLkr
        }
        return ExpenseSummary(expenses.sumOf { it.amountLkr }, byCategory, expenses.size)
    }

    /**
     * Fuel and service are already inside every ride's profit (the running cost per km is
     * fuel plus maintenance), so subtracting them again would count them twice. Only the
     * costs the ride maths does not know about (food, fees, other) come off the profit.
     */
    fun extraExpensesLkr(summary: ExpenseSummary): Double =
        summary.totalLkr - (summary.byCategory[ExpenseCategory.FUEL] ?: 0.0) - (summary.byCategory[ExpenseCategory.SERVICE] ?: 0.0)

    /** Profit of the taken rides minus the costs the ride maths does not cover. Can be negative. */
    fun profitAfterExpenses(takenProfitLkr: Double, summary: ExpenseSummary): Double =
        takenProfitLkr - extraExpensesLkr(summary)
}
