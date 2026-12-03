package com.example.expensetracker.presentation.navigation

import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.TransactionType
import com.example.expensetracker.presentation.security.PinFlow

object Routes {
    const val HOME = "home"
    const val TRANSACTIONS = "transactions"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val CATEGORIES = "categories"
    const val EDITOR = "editor?id={id}&type={type}&account={account}"
    const val PIN = "security/pin/{mode}"

    /** Key on the settings back-stack entry that carries the PIN screen's result message. */
    const val PIN_RESULT = "pin_result"

    fun pin(flow: PinFlow) = "security/pin/${flow.name}"

    /** Only the arguments that are set end up in the route (no more "expenseId=null"). */
    fun editor(id: Int? = null, type: TransactionType? = null, account: Account? = null): String {
        val params = buildList {
            if (id != null) add("id=$id")
            if (type != null) add("type=${type.name}")
            if (account != null) add("account=${account.name}")
        }
        return if (params.isEmpty()) "editor" else "editor?" + params.joinToString("&")
    }
}
