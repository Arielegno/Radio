package io.github.arielegno.radio

import org.junit.Assert.assertEquals
import org.junit.Test

/** Los números escritos con letras (para las voces Estudio). */
class NumerosTest {
    @Test fun numeros() {
        assertEquals("hace veintiocho grados", numerosEnLetras("hace 28 grados"))
        assertEquals("hace treinta y un grados", numerosEnLetras("hace 31°C"))
        assertEquals("hace veintiún grados", numerosEnLetras("hace 21 grados"))
        assertEquals("son las cuatro y veinte", numerosEnLetras("son las 4:20"))
        assertEquals("son las tres y media", numerosEnLetras("son las 15:30"))
        assertEquals("a la una en punto", numerosEnLetras("a la 1:00"))
        assertEquals("del dos mil veintiséis", numerosEnLetras("del 2026"))
        assertEquals("mil novecientos noventa y nueve", numerosEnLetras("1999"))
        assertEquals("cien canciones y ciento cincuenta discos", numerosEnLetras("100 canciones y 150 discos"))
        assertEquals("mil quinientos oyentes", numerosEnLetras("1.500 oyentes"))
        assertEquals("veintiún mil", numerosEnLetras("21000"))
        assertEquals("un millón doscientos mil", numerosEnLetras("1200000"))
        assertEquals("cincuenta por ciento", numerosEnLetras("50%"))
        assertEquals("tres coma cinco", numerosEnLetras("3,5"))
        assertEquals("sin números", numerosEnLetras("sin números"))
    }
}
