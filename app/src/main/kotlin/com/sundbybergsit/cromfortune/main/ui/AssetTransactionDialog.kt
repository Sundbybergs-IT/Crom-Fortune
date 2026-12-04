package com.sundbybergsit.cromfortune.main.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.sundbybergsit.cromfortune.domain.AssetCatalog
import com.sundbybergsit.cromfortune.domain.AssetTransaction
import com.sundbybergsit.cromfortune.domain.AssetType
import com.sundbybergsit.cromfortune.domain.TradableAsset
import com.sundbybergsit.cromfortune.domain.TransactionAction
import com.sundbybergsit.cromfortune.main.R
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private const val ASSET_TRANSACTION_DATE_FORMAT = "MM/dd/yyyy"

internal fun buildAssetTransaction(
    asset: TradableAsset,
    action: TransactionAction,
    dateInMillis: Long,
    quantityText: String,
    unitPriceText: String,
    commissionFeeText: String
): AssetTransaction {
    val quantity = if (action == TransactionAction.DIVIDEND) {
        quantityText.toBigDecimalOrNull() ?: BigDecimal.ZERO
    } else {
        quantityText.toBigDecimalOrNull() ?: throw IllegalArgumentException("Invalid quantity")
    }
    if (action != TransactionAction.DIVIDEND) {
        require(quantity.scale().coerceAtLeast(0) <= asset.quantityScale) {
            "${asset.symbol} supports at most ${asset.quantityScale} decimal places"
        }
    }
    return AssetTransaction(
        assetId = asset.id,
        assetType = asset.type,
        symbol = asset.symbol,
        displayName = asset.displayName,
        quoteCurrencyCode = asset.quoteCurrency.currencyCode,
        action = action,
        dateInMillis = dateInMillis,
        unitPrice = unitPriceText.toBigDecimalOrNull() ?: throw IllegalArgumentException("Invalid price"),
        commissionFee = if (action == TransactionAction.DIVIDEND) BigDecimal.ZERO else (commissionFeeText.ifBlank { "0" }.toBigDecimalOrNull()
            ?: throw IllegalArgumentException("Invalid commission fee")),
        quantity = quantity
    )
}

@Composable
fun RegisterAssetTransactionDialog(
    action: TransactionAction,
    initialAssetId: String? = null,
    initialQuantity: Int? = null,
    initialUnitPrice: Double? = null,
    initialCommissionFee: Double? = null,
    transactionToEdit: AssetTransaction? = null,
    sharesHeldOnExDate: ((assetId: String, dateInMillis: Long) -> BigDecimal)? = null,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (AssetTransaction) -> Unit
) {
    val initialAsset = AssetCatalog.findById(transactionToEdit?.assetId ?: initialAssetId.orEmpty())
    var selectedAction by remember(transactionToEdit) { mutableStateOf(transactionToEdit?.action ?: action) }
    var selectedType by remember(initialAssetId, transactionToEdit) {
        mutableStateOf(initialAsset?.type ?: transactionToEdit?.assetType ?: AssetType.STOCK)
    }
    var selectedAsset by remember(initialAssetId, transactionToEdit) {
        mutableStateOf(initialAsset ?: AssetCatalog.activeAssets.first { it.type == selectedType })
    }
    var assetMenuExpanded by remember { mutableStateOf(false) }
    var unitPrice by remember(transactionToEdit, initialUnitPrice) {
        mutableStateOf(transactionToEdit?.unitPrice?.toPlainString() ?: initialUnitPrice?.toString().orEmpty())
    }
    var commissionFee by remember(transactionToEdit, initialCommissionFee) {
        mutableStateOf(transactionToEdit?.commissionFee?.toPlainString() ?: initialCommissionFee?.toString().orEmpty())
    }
    val dateFormat = remember { SimpleDateFormat(ASSET_TRANSACTION_DATE_FORMAT, Locale.getDefault()) }
    val initialDateInMillis = remember(transactionToEdit) {
        transactionToEdit?.dateInMillis ?: Calendar.getInstance().timeInMillis
    }
    val transactionDate: MutableState<TextFieldValue> = remember {
        mutableStateOf(TextFieldValue(dateFormat.format(initialDateInMillis)))
    }
    val parsedDateInMillis = remember(transactionDate.value.text) {
        try {
            dateFormat.parse(transactionDate.value.text)?.time ?: initialDateInMillis
        } catch (_: Exception) {
            initialDateInMillis
        }
    }
    val calculatedQuantity = remember(selectedAsset.id, parsedDateInMillis, selectedAction) {
        if (selectedAction == TransactionAction.DIVIDEND) {
            if (transactionToEdit != null && transactionToEdit.action == TransactionAction.DIVIDEND && transactionToEdit.assetId == selectedAsset.id && transactionToEdit.dateInMillis == parsedDateInMillis) {
                transactionToEdit.quantity
            } else {
                sharesHeldOnExDate?.invoke(selectedAsset.id, parsedDateInMillis) ?: BigDecimal.ZERO
            }
        } else {
            null
        }
    }
    var quantity by remember(transactionToEdit, selectedAction) {
        mutableStateOf(
            if (transactionToEdit != null && selectedAction == transactionToEdit.action) {
                transactionToEdit.quantity.toPlainString()
            } else if (initialQuantity != null && selectedAction != TransactionAction.DIVIDEND) {
                initialQuantity.toString()
            } else if (selectedAction == TransactionAction.DIVIDEND) {
                calculatedQuantity?.toPlainString().orEmpty()
            } else {
                transactionToEdit?.quantity?.toPlainString().orEmpty()
            }
        )
    }
    if (selectedAction == TransactionAction.DIVIDEND && calculatedQuantity != null) {
        quantity = calculatedQuantity.toPlainString()
    }

    val datePickerState: DatePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDateInMillis
    )
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    val availableAssets = AssetCatalog.activeAssets.filter { asset -> asset.type == selectedType }
        .let { activeAssets ->
            if (selectedAsset.type == selectedType && !selectedAsset.isActive) {
                listOf(selectedAsset) + activeAssets
            } else {
                activeAssets
            }
        }
    val parsedQuantity = quantity.toBigDecimalOrNull()
    val quantityIsValid = if (selectedAction == TransactionAction.DIVIDEND) {
        parsedQuantity != null && parsedQuantity > BigDecimal.ZERO
    } else {
        parsedQuantity != null && parsedQuantity > BigDecimal.ZERO &&
            parsedQuantity.scale().coerceAtLeast(0) <= selectedAsset.quantityScale
    }
    val parsedUnitPrice = unitPrice.toBigDecimalOrNull()
    val unitPriceIsValid = parsedUnitPrice != null && parsedUnitPrice > BigDecimal.ZERO
    val parsedCommission = commissionFee.ifBlank { "0" }.toBigDecimalOrNull()
    val commissionIsValid = selectedAction == TransactionAction.DIVIDEND || (parsedCommission != null && parsedCommission >= BigDecimal.ZERO)
    val formIsValid = quantityIsValid && unitPriceIsValid && commissionIsValid

    if (showDatePicker) {
        DateSelectionDialog(
            onDismiss = { showDatePicker = false },
            datePickerState = datePickerState,
            dateMutableState = transactionDate,
            simpleDateFormat = dateFormat
        )
    }

    val localContext = LocalContext.current
    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text(stringResource(R.string.generic_dialog_title_are_you_sure)) },
            text = { Text(stringResource(R.string.home_delete_stock_order, transactionDate.value.text)) },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        onDelete?.invoke()
                        showDeleteConfirmation = false
                    } catch (e: Exception) {
                        showDeleteConfirmation = false
                        android.widget.Toast.makeText(localContext, e.message ?: localContext.resources.getString(R.string.generic_error_invalid_quantity), android.widget.Toast.LENGTH_LONG).show()
                    }
                }) { Text(stringResource(R.string.action_delete).uppercase()) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text(stringResource(android.R.string.cancel).uppercase())
                }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (transactionToEdit != null) R.string.asset_transaction_title_edit
                    else if (selectedAction == TransactionAction.BUY) R.string.asset_transaction_title_buy
                    else if (selectedAction == TransactionAction.SELL) R.string.asset_transaction_title_sell
                    else R.string.asset_transaction_title_dividend
                )
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.asset_transaction_asset_type),
                    style = MaterialTheme.typography.labelMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssetType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                if (selectedType != type) {
                                    selectedType = type
                                    selectedAsset = AssetCatalog.activeAssets.first { it.type == type }
                                    if (selectedType == AssetType.CRYPTO && selectedAction == TransactionAction.DIVIDEND) {
                                        selectedAction = TransactionAction.BUY
                                    }
                                }
                            },
                            label = { Text(assetTypeName(type)) }
                        )
                    }
                }
                if (transactionToEdit != null || action == TransactionAction.DIVIDEND) {
                    val availableActions = if (selectedType == AssetType.STOCK) {
                        TransactionAction.entries
                    } else {
                        listOf(TransactionAction.BUY, TransactionAction.SELL)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableActions.forEach { transactionAction ->
                            FilterChip(
                                selected = selectedAction == transactionAction,
                                onClick = { selectedAction = transactionAction; saveError = null },
                                label = {
                                    Text(
                                        stringResource(
                                            when (transactionAction) {
                                                TransactionAction.BUY -> R.string.asset_transaction_confirm_buy
                                                TransactionAction.SELL -> R.string.asset_transaction_confirm_sell
                                                TransactionAction.DIVIDEND -> R.string.asset_transaction_confirm_dividend
                                            }
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
                Box(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = "${selectedAsset.displayName} (${selectedAsset.symbol})", onValueChange = {}, readOnly = true,
                        label = { Text(stringResource(R.string.asset_transaction_asset)) },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(Modifier.matchParentSize().clickable { assetMenuExpanded = true })
                    DropdownMenu(assetMenuExpanded, { assetMenuExpanded = false }) {
                        availableAssets.forEach { asset ->
                            DropdownMenuItem(text = { Text("${asset.displayName} (${asset.symbol})") }, onClick = {
                                selectedAsset = asset
                                assetMenuExpanded = false
                            })
                        }
                    }
                }
                Box(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = transactionDate.value.text, onValueChange = {}, readOnly = true,
                        label = { Text(stringResource(if (selectedAction == TransactionAction.DIVIDEND) R.string.asset_transaction_ex_date else R.string.generic_date)) },
                        trailingIcon = { Icon(Icons.Default.CalendarToday, null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(Modifier.matchParentSize().clickable { showDatePicker = true })
                }
                if (selectedAction == TransactionAction.DIVIDEND) {
                    Text(
                        text = if (parsedQuantity != null && parsedQuantity > BigDecimal.ZERO) {
                            stringResource(R.string.asset_transaction_shares_held_on_ex_date, quantity)
                        } else {
                            stringResource(R.string.generic_error_no_shares_on_day_x)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (parsedQuantity != null && parsedQuantity > BigDecimal.ZERO) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                    OutlinedTextField(
                        value = unitPrice, onValueChange = { unitPrice = it; saveError = null }, singleLine = true,
                        label = { Text(stringResource(R.string.asset_transaction_dividend_per_share)) },
                        suffix = { Text(selectedAsset.quoteCurrency.currencyCode) },
                        isError = unitPrice.isNotEmpty() && !unitPriceIsValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quantity, onValueChange = { quantity = it; saveError = null }, singleLine = true,
                            label = { Text(stringResource(R.string.home_add_stock_quantity_label)) },
                            isError = quantity.isNotEmpty() && !quantityIsValid,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = unitPrice, onValueChange = { unitPrice = it; saveError = null }, singleLine = true,
                            label = { Text(stringResource(R.string.asset_transaction_price)) },
                            suffix = { Text(selectedAsset.quoteCurrency.currencyCode) },
                            isError = unitPrice.isNotEmpty() && !unitPriceIsValid,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = commissionFee, onValueChange = { commissionFee = it; saveError = null }, singleLine = true,
                        label = { Text(stringResource(R.string.generic_commission_fee)) }, suffix = { Text("SEK") },
                        isError = commissionFee.isNotEmpty() && !commissionIsValid,
                        supportingText = saveError?.let { message -> ({ Text(message) }) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = { showDeleteConfirmation = true }) {
                        Text(stringResource(R.string.action_delete))
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
            }
        },
        confirmButton = {
            TextButton(enabled = formIsValid, onClick = {
                try {
                    val dateInMillis = checkNotNull(dateFormat.parse(transactionDate.value.text)).time
                    onSave(buildAssetTransaction(selectedAsset, selectedAction, dateInMillis, quantity, unitPrice, commissionFee))
                    onDismiss()
                } catch (exception: RuntimeException) {
                    saveError = exception.message ?: "Invalid transaction"
                }
            }) {
                Text(
                    stringResource(
                        if (transactionToEdit != null) R.string.action_save
                        else if (selectedAction == TransactionAction.BUY) R.string.asset_transaction_confirm_buy
                        else if (selectedAction == TransactionAction.SELL) R.string.asset_transaction_confirm_sell
                        else R.string.asset_transaction_confirm_dividend
                    )
                )
            }
        }
    )
}

@Composable
private fun assetTypeName(type: AssetType): String = stringResource(
    if (type == AssetType.STOCK) R.string.asset_type_stock else R.string.asset_type_crypto
)
