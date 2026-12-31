package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class ExpensesViewModel(private val repository: ExpenseRepository) : ViewModel() {

    /** The newest first. */
    val expenses: StateFlow<List<Expense>> = repository.newestFirst
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(expense: NewExpense) = repository.add(expense)

    fun delete(expense: Expense) = repository.delete(expense)
}
