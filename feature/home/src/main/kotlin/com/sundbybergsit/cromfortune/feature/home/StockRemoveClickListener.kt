package com.sundbybergsit.cromfortune.feature.home.view

import android.content.Context

internal interface StockRemoveClickListener {

    fun onClickRemove(context: Context, stockSymbol : String)

}

