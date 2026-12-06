package com.tuapp.tabatatrainer.util.profile

/** Texto de un campo del perfil ya leído (spec 012, plan §2). */
sealed class FieldInput<out T> {
    /** Campo vacío: borrar el dato. */
    object Empty : FieldInput<Nothing>()
    /** No es un número: no se guarda. */
    object Invalid : FieldInput<Nothing>()
    data class Value<T>(val value: T) : FieldInput<T>()
}

/** Lectura y escritura de los campos numéricos del perfil. Kotlin puro. */
object ProfileInput {
    fun parseInt(text: String): FieldInput<Int> {
        val t = text.trim()
        if (t.isEmpty()) return FieldInput.Empty
        return t.toIntOrNull()?.let { FieldInput.Value(it) } ?: FieldInput.Invalid
    }

    /** Acepta coma o punto: «72,5» y «72.5». */
    fun parseDecimal(text: String): FieldInput<Float> {
        val t = text.trim().replace(',', '.')
        if (t.isEmpty()) return FieldInput.Empty
        val v = t.toFloatOrNull()?.takeIf { it.isFinite() } ?: return FieldInput.Invalid
        return FieldInput.Value(v)
    }

    /** 72,5 → «72,5»; 72,0 → «72». Null → «». */
    fun formatWeight(kg: Float?): String {
        if (kg == null) return ""
        val r = ProfileRules.roundWeight(kg)
        return if (r % 1f == 0f) r.toInt().toString() else r.toString().replace('.', ',')
    }

    fun formatInt(value: Int?): String = value?.toString() ?: ""
}
