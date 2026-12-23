package com.josyrus.openpos.domain.model

import androidx.annotation.StringRes
import com.josyrus.openpos.R

/** Permisos que el administrador da a cada rol: uno por acción, con las mismas claves que el POS de escritorio (Perm en User.h). */
object Perm {
    const val SELL = 1L                // cobrar, abrir caja y registrar entradas
    const val DISCOUNT = 1L shl 1
    const val CANCEL = 1L shl 2        // vaciar el ticket, quitar productos o bajar cantidades
    const val RETURNS = 1L shl 3
    const val RETURN_VOUCHER = 1L shl 4
    const val CASH_OUT = 1L shl 5
    const val CUT = 1L shl 6
    const val CUT_EXPECTED = 1L shl 7  // con corte a ciegas, ver cuánto debería haber
    const val AUTHORIZE = 1L shl 8     // aprueba las acciones con candado de otros; las suyas no lo piden
    const val TABLES = 1L shl 9
    const val KITCHEN = 1L shl 10
    const val TABLES_ADMIN = 1L shl 11 // agregar mesas, sus QR y atender las de otros meseros
    const val PRODUCTS = 1L shl 12
    const val PRODUCTS_OFF = 1L shl 13
    const val PRODUCTS_CSV = 1L shl 14
    const val CUSTOMERS = 1L shl 15
    const val CUSTOMERS_DELETE = 1L shl 16
    const val PROMOTIONS = 1L shl 17
    const val STATS = 1L shl 18
    const val USERS = 1L shl 19        // usuarios con menos permisos que él
    const val USERS_DELETE = 1L shl 20
    const val ROLES = 1L shl 21        // roles con menos permisos que él
    const val LOGS = 1L shl 22
    const val CFG_STORE = 1L shl 23
    const val CFG_TELEGRAM = 1L shl 24
    const val CFG_GAMES = 1L shl 25
    const val CFG_RETURNS = 1L shl 26
    const val ALL = (1L shl 27) - 1

    /** Con candado al darlos por primera vez, y en los roles de antes. */
    const val LOCKED_BY_DEFAULT = DISCOUNT or CANCEL or RETURNS or CASH_OUT or CUT
    /** Sin candado: autorizar (nadie se autoriza a sí mismo), mesas y cocina (se usan en teléfonos sin quien autorice) y ver lo esperado. */
    const val LOCKABLE = ALL and (AUTHORIZE or TABLES or KITCHEN or CUT_EXPECTED).inv()

    class Def(val bit: Long, val key: String, @param:StringRes val group: Int, @param:StringRes val label: Int)

    val defs = listOf(
        Def(SELL, "venta.cobrar", R.string.perm_group_sales, R.string.perm_sell),
        Def(DISCOUNT, "venta.descuento", R.string.perm_group_sales, R.string.perm_discount),
        Def(CANCEL, "venta.cancelar", R.string.perm_group_sales, R.string.perm_cancel),
        Def(RETURNS, "venta.devolucion", R.string.perm_group_sales, R.string.perm_returns),
        Def(RETURN_VOUCHER, "venta.devolucion.vale", R.string.perm_group_sales, R.string.perm_return_voucher),
        Def(CASH_OUT, "caja.salida", R.string.perm_group_sales, R.string.perm_cash_out),
        Def(CUT, "caja.corte", R.string.perm_group_sales, R.string.perm_cut),
        Def(CUT_EXPECTED, "caja.esperado", R.string.perm_group_sales, R.string.perm_cut_expected),
        Def(AUTHORIZE, "autorizar", R.string.perm_group_sales, R.string.perm_authorize),
        Def(TABLES, "mesa.atender", R.string.perm_group_restaurant, R.string.perm_tables),
        Def(KITCHEN, "cocina.ver", R.string.perm_group_restaurant, R.string.perm_kitchen),
        Def(TABLES_ADMIN, "mesa.administrar", R.string.perm_group_restaurant, R.string.perm_tables_admin),
        Def(PRODUCTS, "producto.editar", R.string.perm_group_catalog, R.string.perm_products),
        Def(PRODUCTS_OFF, "producto.baja", R.string.perm_group_catalog, R.string.perm_products_off),
        Def(PRODUCTS_CSV, "producto.csv", R.string.perm_group_catalog, R.string.perm_products_csv),
        Def(CUSTOMERS, "cliente.editar", R.string.perm_group_catalog, R.string.perm_customers),
        Def(CUSTOMERS_DELETE, "cliente.borrar", R.string.perm_group_catalog, R.string.perm_customers_delete),
        Def(PROMOTIONS, "promocion", R.string.perm_group_catalog, R.string.perm_promotions),
        Def(STATS, "estadisticas", R.string.perm_group_admin, R.string.perm_stats),
        Def(USERS, "usuario.editar", R.string.perm_group_admin, R.string.perm_users),
        Def(USERS_DELETE, "usuario.borrar", R.string.perm_group_admin, R.string.perm_users_delete),
        Def(ROLES, "rol.editar", R.string.perm_group_admin, R.string.perm_roles),
        Def(LOGS, "registros", R.string.perm_group_admin, R.string.perm_logs),
        Def(CFG_STORE, "config.tienda", R.string.perm_group_config, R.string.perm_cfg_store),
        Def(CFG_TELEGRAM, "config.telegram", R.string.perm_group_config, R.string.perm_cfg_telegram),
        Def(CFG_GAMES, "config.juegos", R.string.perm_group_config, R.string.perm_cfg_games),
        Def(CFG_RETURNS, "config.devoluciones", R.string.perm_group_config, R.string.perm_cfg_returns),
    )

    /** Los cinco permisos generales de antes: cada uno se expande a lo que permitía, como en el POS. */
    private val legacy = mapOf(
        "ventas" to (SELL or LOCKED_BY_DEFAULT), "mesas" to TABLES, "cocina" to KITCHEN,
        "productos" to (PRODUCTS or PRODUCTS_OFF or PRODUCTS_CSV or CUSTOMERS or CUSTOMERS_DELETE or PROMOTIONS or TABLES_ADMIN or STATS or CFG_GAMES),
        "usuarios" to (USERS or AUTHORIZE))

    /** Se guardan como texto ("candados,venta.cobrar,caja.corte!"): agregar un permiso después no cambia la tabla. */
    fun toText(perms: Long, locked: Long = 0) = (listOf("candados") + defs.filter { perms and it.bit != 0L }
        .map { it.key + if (locked and it.bit and LOCKABLE != 0L) "!" else "" }).joinToString(",")

    /** Permisos y candados de un texto; los roles de antes (sin claves nuevas) se expanden y llevan los candados de siempre. */
    fun fromText(text: String): Pair<Long, Long> {
        val keys = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        fun bits(list: List<String>) = list.fold(0L) { acc, k -> acc or (defs.firstOrNull { it.key == k }?.bit ?: 0) }
        val perms = bits(keys.map { it.removeSuffix("!") })
        if (perms != 0L) return perms to
            ((if ("candados" in keys) bits(keys.filter { it.endsWith('!') }.map { it.dropLast(1) }) else LOCKED_BY_DEFAULT) and perms and LOCKABLE)
        val old = keys.fold(0L) { acc, k -> acc or (legacy[k] ?: 0) }
        return old to (old and LOCKED_BY_DEFAULT)
    }
}

/**
 * Rol personalizado: el administrador le pone nombre y elige sus permisos. El administrador no es un rol de la tabla:
 * siempre tiene todos los permisos y nadie se los puede quitar. [locked]: los que piden que alguien con Autorizar apruebe.
 */
data class Role(val id: Long, val name: String, val perms: Long, val locked: Long = 0) {
    val isAdmin get() = id == ADMIN_ID
    fun has(perm: Long) = isAdmin || perms and perm == perm
    fun needsAuthorization(perm: Long) = !isAdmin && locked and perm != 0L && !has(Perm.AUTHORIZE)

    /** En el teléfono, pantalla de cocina en vez de la del mesero. */
    val isCook get() = !isAdmin && perms and Perm.KITCHEN != 0L && perms and Perm.TABLES == 0L
    /** Con solo cocina se entra desde otro teléfono (modo conectado), no aquí. */
    val canLogInHere get() = isAdmin || perms and Perm.KITCHEN.inv() != 0L

    /** Lo que él tiene con candado, el rol también: no se da sin candado lo que uno mismo debe pedir autorizado. */
    private fun locksCovered(r: Role) = isAdmin || has(Perm.AUTHORIZE) || r.perms and locked and r.locked.inv() == 0L
    /** Puede dar ese rol: el admin cualquiera; con Usuarios, solo uno con menos que él y sin Usuarios. */
    fun canAssign(r: Role) = isAdmin || (!r.isAdmin && has(Perm.USERS) && r.perms and Perm.USERS == 0L && r.perms and perms.inv() == 0L && locksCovered(r))
    /** Crear o cambiar un rol: con Roles, uno que no sea el suyo, con menos permisos que él y sin Usuarios ni Roles. */
    fun canEdit(r: Role) = isAdmin || (has(Perm.ROLES) && r.id != id && r.perms and (Perm.USERS or Perm.ROLES) == 0L &&
        r.perms and perms.inv() == 0L && locksCovered(r))

    companion object {
        const val ADMIN_ID = -1L
        val Admin = Role(ADMIN_ID, "", Perm.ALL)
        fun of(id: Long, name: String, text: String) = Perm.fromText(text).let { (perms, locked) -> Role(id, name, perms, locked) }
    }
}
