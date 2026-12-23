package com.josyrus.openpos.domain

import androidx.annotation.StringRes
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.model.Customer

/** Mismas reglas que Clientes del POS. null = está bien. */
@StringRes fun customerProblem(c: Customer): Int? = when {
    c.name.isBlank() -> R.string.customers_name_required
    !Regex("^\\d{1,20}$").matches(c.number) -> R.string.customers_number_invalid
    !Regex("^[0-9 +()-]*$").matches(c.phone) || c.phone.count(Char::isDigit) < 7 -> R.string.customers_phone_invalid
    c.email.isNotEmpty() && !Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(c.email) -> R.string.customers_email_invalid
    c.rfc.isNotEmpty() && !Regex("^[A-ZÑ&]{3,4}\\d{6}[A-Z0-9]{3}$").matches(c.rfc) -> R.string.customers_rfc_invalid
    c.discount !in 0.0..100.0 -> R.string.customers_discount_invalid
    else -> null
}
