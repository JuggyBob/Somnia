package com.example.model

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

sealed interface UiText {
    data class Dynamic(val value: String) : UiText
    class Resource(@StringRes val resId: Int, vararg val args: Any) : UiText
    class Plural(@PluralsRes val resId: Int, val quantity: Int, vararg val args: Any) : UiText

    @Composable
    fun asString(): String = when (this) {
        is Dynamic -> value
        is Resource -> stringResource(resId, *resolveComposeArgs(args))
        is Plural -> pluralStringResource(resId, quantity, *resolveComposeArgs(args))
    }

    fun asString(context: Context): String = when (this) {
        is Dynamic -> value
        is Resource -> context.getString(resId, *resolveContextArgs(context, args))
        is Plural -> context.resources.getQuantityString(resId, quantity, *resolveContextArgs(context, args))
    }

    companion object {
        @Composable
        private fun resolveComposeArgs(args: Array<out Any>): Array<Any> = Array(args.size) { index ->
            when (val arg = args[index]) {
                is UiText -> arg.asString()
                else -> arg
            }
        }

        private fun resolveContextArgs(context: Context, args: Array<out Any>): Array<Any> = Array(args.size) { index ->
            when (val arg = args[index]) {
                is UiText -> arg.asString(context)
                else -> arg
            }
        }
    }
}
