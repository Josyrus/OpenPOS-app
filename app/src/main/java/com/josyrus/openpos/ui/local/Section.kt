package com.josyrus.openpos.ui.local

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.domain.model.Role

/** Secciones, las mismas que la barra del POS de escritorio; cada una sale con cualquiera de sus permisos [any]. [key]: para apagarla en Ajustes. */
enum class Section(@param:StringRes val label: Int, @param:DrawableRes val icon: Int, private val any: Long, val key: String = "") {
    Tables(R.string.section_tables, R.drawable.ic_tools_kitchen_2, Perm.SELL or Perm.TABLES or Perm.TABLES_ADMIN),
    Sell(R.string.section_sales, R.drawable.ic_shopping_cart, Perm.SELL),
    Orders(R.string.section_orders, R.drawable.ic_clipboard_list, Perm.SELL, "pedidos"),
    Returns(R.string.section_returns, R.drawable.ic_receipt_refund, Perm.RETURNS, "devoluciones"),
    Cut(R.string.section_cut, R.drawable.ic_cash_register, Perm.SELL or Perm.CUT or Perm.CASH_OUT, "corte"),
    Stats(R.string.section_stats, R.drawable.ic_chart_bar, Perm.STATS, "estadisticas"),
    Products(R.string.section_products, R.drawable.ic_package, Perm.PRODUCTS or Perm.PRODUCTS_OFF or Perm.PRODUCTS_CSV),
    Customers(R.string.section_customers, R.drawable.ic_address_book, Perm.CUSTOMERS or Perm.CUSTOMERS_DELETE, "clientes"),
    Promotions(R.string.section_promotions, R.drawable.ic_discount, Perm.PROMOTIONS, "promociones"),
    Users(R.string.section_users, R.drawable.ic_users, Perm.USERS or Perm.USERS_DELETE or Perm.ROLES),
    Logs(R.string.section_logs, R.drawable.ic_file_text, Perm.LOGS, "registros"),
    Config(R.string.section_settings, R.drawable.ic_settings, Perm.CFG_STORE or Perm.CFG_TELEGRAM or Perm.CFG_GAMES or Perm.CFG_RETURNS);

    companion object {
        /** [hidden]: las que el dueño apagó porque no las usa. En restaurante no hay devoluciones: un platillo servido no se devuelve. */
        fun visible(role: Role, restaurant: Boolean, hidden: Set<String>) = entries.filter { s ->
            (role.isAdmin || role.perms and s.any != 0L) && (s.key.isEmpty() || s.key !in hidden) && when (s) { Tables -> restaurant; Returns -> !restaurant; else -> true }
        }
    }
}
