package com.example.util

import java.util.Locale

/**
 * Pure Kotlin recursive-descent arithmetic evaluator supporting +, -, *, / and Turkish decimal commas.
 * Returns null if the expression is empty, incomplete, or divides by zero.
 */
object CalculatorEvaluator {
    fun evaluate(rawExpression: String): Double? {
        val expr = rawExpression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(",", ".")
            .replace(" ", "")
            .trim()
        if (expr.isEmpty()) return null

        val parser = Parser(expr)
        return try {
            val value = parser.parseExpression()
            if (parser.isAtEnd() && value.isFinite()) value else null
        } catch (_: Exception) {
            null
        }
    }

    fun formatResult(value: Double): String {
        val rounded = kotlin.math.round(value * 100.0) / 100.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.').replace('.', ',')
        }
    }

    private class Parser(private val input: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= input.length

        private fun peek(): Char? = if (pos < input.length) input[pos] else null

        fun parseExpression(): Double {
            var left = parseTerm()
            while (pos < input.length) {
                when (input[pos]) {
                    '+' -> {
                        pos++
                        left += parseTerm()
                    }
                    '-' -> {
                        pos++
                        left -= parseTerm()
                    }
                    else -> return left
                }
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parseFactor()
            while (pos < input.length) {
                when (input[pos]) {
                    '*' -> {
                        pos++
                        left *= parseFactor()
                    }
                    '/' -> {
                        pos++
                        val divisor = parseFactor()
                        if (divisor == 0.0) throw ArithmeticException("Division by zero")
                        left /= divisor
                    }
                    else -> return left
                }
            }
            return left
        }

        private fun parseFactor(): Double {
            val ch = peek() ?: throw IllegalArgumentException("Unexpected end")
            if (ch == '+') {
                pos++
                return parseFactor()
            }
            if (ch == '-') {
                pos++
                return -parseFactor()
            }
            val start = pos
            var dotCount = 0
            while (pos < input.length) {
                val c = input[pos]
                if (c.isDigit()) {
                    pos++
                } else if (c == '.' && dotCount == 0) {
                    dotCount++
                    pos++
                } else {
                    break
                }
            }
            if (pos == start) throw IllegalArgumentException("Expected number")
            return input.substring(start, pos).toDouble()
        }
    }
}
