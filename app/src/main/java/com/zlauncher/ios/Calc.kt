package com.zlauncher.ios

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

/** Tiny calculator for Spotlight ("2+2", "15% ... ", "(3*4)/2"). */
object Calc {
    fun evaluate(input: String): Double? {
        val s = input.replace(" ", "").replace(',', '.').replace('x', '*').replace('×', '*').replace('÷', '/')
        if (s.isEmpty() || !s.any { it.isDigit() } || s.none { it in "+-*/^%" }) return null
        if (s.any { it !in "0123456789.+-*/^%()" }) return null
        return try {
            val p = Parser(s)
            val v = p.expr()
            if (p.pos != s.length) null else v.takeIf { it.isFinite() }
        } catch (e: Exception) {
            null
        }
    }

    fun format(v: Double): String =
        if (v == floor(v) && abs(v) < 1e15) v.toLong().toString()
        else String.format(java.util.Locale.US, "%.8f", v).trimEnd('0').trimEnd('.').replace('.', ',')

    private class Parser(val s: String) {
        var pos = 0
        private fun peek() = if (pos < s.length) s[pos] else '\u0000'

        fun expr(): Double {
            var v = term()
            while (true) {
                when (peek()) {
                    '+' -> { pos++; v += term() }
                    '-' -> { pos++; v -= term() }
                    else -> return v
                }
            }
        }

        private fun term(): Double {
            var v = factor()
            while (true) {
                when (peek()) {
                    '*' -> { pos++; v *= factor() }
                    '/' -> { pos++; v /= factor() }
                    '%' -> { pos++; v %= factor() }
                    else -> return v
                }
            }
        }

        private fun factor(): Double {
            val b = unary()
            return if (peek() == '^') { pos++; b.pow(factor()) } else b
        }

        private fun unary(): Double = when (peek()) {
            '-' -> { pos++; -unary() }
            '+' -> { pos++; unary() }
            else -> primary()
        }

        private fun primary(): Double {
            if (peek() == '(') {
                pos++
                val v = expr()
                check(peek() == ')')
                pos++
                return v
            }
            val start = pos
            while (peek().isDigit() || peek() == '.') pos++
            check(start != pos)
            return s.substring(start, pos).toDouble()
        }
    }
}
