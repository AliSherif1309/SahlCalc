package com.sahl.calc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class AngleUnit { DEG, RAD }

enum class CalcError {
    DIVIDE_BY_ZERO,
    INVALID_DOMAIN,
    SYNTAX_ERROR,
    OVERFLOW,
}

sealed class EvalResult {
    data class Ok(val value: BigDecimal) : EvalResult()
    data class Error(val kind: CalcError) : EvalResult()
}

/**
 * Exact BigDecimal-backed expression parser and evaluator.
 * Supports: +, -, × (*), ÷ (/), parentheses, ^ (right-associative power),
 * postfix % (with smart A ± B% handling), √ (sqrt), sin, cos, tan, log, ln,
 * constants π and e, implicit multiplication (2π, 2(3+4), (2)(3), 2sin(30)),
 * and DEG/RAD mode.
 */
object ExpressionEvaluator {
    private val MC = MathContext.DECIMAL128
    private val PI_BD = BigDecimal("3.14159265358979323846264338327950288")
    private val E_BD = BigDecimal("2.71828182845904523536028747135266250")
    private val HUNDRED = BigDecimal("100")
    private val MAX_EXP_ABS = 1_000_000

    private sealed class Token {
        data class Num(val value: BigDecimal) : Token()
        data class Op(val ch: Char) : Token()
        data class Func(val name: String) : Token()
        data object LParen : Token()
        data object RParen : Token()
        data object Percent : Token()
        data class Const(val name: String) : Token()
    }

    private class EvalException(val error: CalcError) : RuntimeException()

    fun evaluate(rawInput: String, angleUnit: AngleUnit = AngleUnit.DEG): EvalResult {
        val cleaned = NumeralFormatter.toAsciiDigits(rawInput)
            .replace('×', '*')
            .replace('·', '*')
            .replace('÷', '/')
            .replace('−', '-')
            .replace("sqrt", "√")
            .replace("pi", "π", ignoreCase = true)
            .replace(",", "")
            .trim()
        if (cleaned.isEmpty()) return EvalResult.Error(CalcError.SYNTAX_ERROR)

        return try {
            val rawTokens = tokenize(cleaned)
            val tokens = insertImplicitMultiplication(rawTokens)
            val parser = Parser(tokens, angleUnit)
            val value = parser.parseExpression()
            if (!parser.isAtEnd()) throw EvalException(CalcError.SYNTAX_ERROR)
            val normalized = if (value.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else value.stripTrailingZeros()
            EvalResult.Ok(normalized)
        } catch (e: EvalException) {
            EvalResult.Error(e.error)
        } catch (_: ArithmeticException) {
            EvalResult.Error(CalcError.OVERFLOW)
        } catch (_: NumberFormatException) {
            EvalResult.Error(CalcError.SYNTAX_ERROR)
        }
    }

    private fun tokenize(input: String): List<Token> {
        val out = mutableListOf<Token>()
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                ch.isWhitespace() -> i++
                ch.isDigit() || ch == '.' -> {
                    val start = i
                    var seenDot = false
                    while (i < input.length && (input[i].isDigit() || input[i] == '.')) {
                        if (input[i] == '.') {
                            if (seenDot) throw EvalException(CalcError.SYNTAX_ERROR)
                            seenDot = true
                        }
                        i++
                    }
                    val numStr = input.substring(start, i)
                    if (numStr == ".") throw EvalException(CalcError.SYNTAX_ERROR)
                    out.add(Token.Num(BigDecimal(numStr)))
                }
                ch == '+' || ch == '-' || ch == '*' || ch == '/' || ch == '^' -> {
                    out.add(Token.Op(ch)); i++
                }
                ch == '(' -> { out.add(Token.LParen); i++ }
                ch == ')' -> { out.add(Token.RParen); i++ }
                ch == '%' -> { out.add(Token.Percent); i++ }
                ch == 'π' -> { out.add(Token.Const("pi")); i++ }
                ch == '√' -> { out.add(Token.Func("sqrt")); i++ }
                ch.isLetter() -> {
                    val start = i
                    while (i < input.length && input[i].isLetter()) i++
                    val word = input.substring(start, i).lowercase()
                    when (word) {
                        "sin", "cos", "tan", "log", "ln", "sqrt" -> out.add(Token.Func(word))
                        "e" -> out.add(Token.Const("e"))
                        "pi" -> out.add(Token.Const("pi"))
                        else -> throw EvalException(CalcError.SYNTAX_ERROR)
                    }
                }
                else -> throw EvalException(CalcError.SYNTAX_ERROR)
            }
        }
        return out
    }

    private fun insertImplicitMultiplication(tokens: List<Token>): List<Token> {
        if (tokens.size < 2) return tokens
        val out = ArrayList<Token>(tokens.size + 4)
        for (i in tokens.indices) {
            val cur = tokens[i]
            out.add(cur)
            if (i + 1 < tokens.size) {
                val next = tokens[i + 1]
                val endsValue = cur is Token.Num || cur is Token.Const || cur is Token.RParen || cur is Token.Percent
                val startsValue = next is Token.Num || next is Token.Const || next is Token.LParen || next is Token.Func
                if (endsValue && startsValue) {
                    out.add(Token.Op('*'))
                }
            }
        }
        return out
    }

    private class Parser(
        private val tokens: List<Token>,
        private val angleUnit: AngleUnit,
    ) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= tokens.size
        private fun peek(): Token? = if (pos < tokens.size) tokens[pos] else null
        private fun advance(): Token = tokens[pos++]

        fun parseExpression(): BigDecimal {
            var left = parseTerm()
            while (true) {
                val op = peek()
                if (op is Token.Op && (op.ch == '+' || op.ch == '-')) {
                    advance()
                    val savedPos = pos
                    val right = parseTerm()
                    val isSimplePercent = pos > savedPos && tokens[pos - 1] is Token.Percent &&
                        tokens.subList(savedPos, pos).all { it is Token.Num || it is Token.Percent }
                    val effectiveRight = if (isSimplePercent) {
                        left.multiply(right, MC)
                    } else {
                        right
                    }
                    left = if (op.ch == '+') left.add(effectiveRight, MC) else left.subtract(effectiveRight, MC)
                } else {
                    break
                }
            }
            return left
        }

        private fun parseTerm(): BigDecimal {
            var left = parseUnary()
            while (true) {
                val op = peek()
                if (op is Token.Op && (op.ch == '*' || op.ch == '/')) {
                    advance()
                    val right = parseUnary()
                    left = if (op.ch == '*') {
                        left.multiply(right, MC)
                    } else {
                        if (right.compareTo(BigDecimal.ZERO) == 0) throw EvalException(CalcError.DIVIDE_BY_ZERO)
                        left.divide(right, MC)
                    }
                } else {
                    break
                }
            }
            return left
        }

        private fun parseUnary(): BigDecimal {
            val tok = peek()
            if (tok is Token.Op && (tok.ch == '+' || tok.ch == '-')) {
                advance()
                val v = parseUnary()
                return if (tok.ch == '-') v.negate() else v
            }
            return parsePower()
        }

        private fun parsePower(): BigDecimal {
            val base = parsePostfix()
            val op = peek()
            if (op is Token.Op && op.ch == '^') {
                advance()
                val exponent = parseUnary()
                return computePower(base, exponent)
            }
            return base
        }

        private fun parsePostfix(): BigDecimal {
            var value = parsePrimary()
            while (peek() is Token.Percent) {
                advance()
                value = value.divide(HUNDRED, MC)
            }
            return value
        }

        private fun parsePrimary(): BigDecimal {
            val tok = peek() ?: throw EvalException(CalcError.SYNTAX_ERROR)
            return when (tok) {
                is Token.Num -> { advance(); tok.value }
                is Token.Const -> {
                    advance()
                    when (tok.name) {
                        "pi" -> PI_BD
                        "e" -> E_BD
                        else -> throw EvalException(CalcError.SYNTAX_ERROR)
                    }
                }
                is Token.LParen -> {
                    advance()
                    val v = parseExpression()
                    if (peek() !is Token.RParen) throw EvalException(CalcError.SYNTAX_ERROR)
                    advance()
                    v
                }
                is Token.Func -> {
                    advance()
                    val arg = if (peek() is Token.LParen) {
                        advance()
                        val inner = parseExpression()
                        if (peek() !is Token.RParen) throw EvalException(CalcError.SYNTAX_ERROR)
                        advance()
                        inner
                    } else if (tok.name == "sqrt") {
                        parseUnary()
                    } else {
                        throw EvalException(CalcError.SYNTAX_ERROR)
                    }
                    applyFunction(tok.name, arg)
                }
                else -> throw EvalException(CalcError.SYNTAX_ERROR)
            }
        }

        private fun computePower(base: BigDecimal, exp: BigDecimal): BigDecimal {
            // Exact integer power path for BigDecimal precision.
            val strippedExp = exp.stripTrailingZeros()
            if (strippedExp.scale() <= 0) {
                val intExp = try {
                    strippedExp.intValueExact()
                } catch (_: ArithmeticException) {
                    throw EvalException(CalcError.OVERFLOW)
                }
                if (abs(intExp) > MAX_EXP_ABS) throw EvalException(CalcError.OVERFLOW)
                if (intExp < 0 && base.compareTo(BigDecimal.ZERO) == 0) {
                    throw EvalException(CalcError.DIVIDE_BY_ZERO)
                }
                return base.pow(intExp, MC)
            }
            val b = base.toDouble()
            val e = exp.toDouble()
            if (b < 0.0) throw EvalException(CalcError.INVALID_DOMAIN)
            if (b == 0.0 && e < 0.0) throw EvalException(CalcError.DIVIDE_BY_ZERO)
            val res = b.pow(e)
            if (res.isNaN() || res.isInfinite()) throw EvalException(CalcError.OVERFLOW)
            return cleanDouble(res)
        }

        private fun applyFunction(name: String, arg: BigDecimal): BigDecimal {
            return when (name) {
                "sqrt" -> {
                    if (arg < BigDecimal.ZERO) throw EvalException(CalcError.INVALID_DOMAIN)
                    if (arg.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO
                    if (android.os.Build.VERSION.SDK_INT >= 33) {
                        arg.sqrt(MC)
                    } else {
                        val d = sqrt(arg.toDouble())
                        if (d.isNaN() || d.isInfinite()) throw EvalException(CalcError.INVALID_DOMAIN)
                        cleanDouble(d)
                    }
                }
                "log" -> {
                    if (arg <= BigDecimal.ZERO) throw EvalException(CalcError.INVALID_DOMAIN)
                    val d = log10(arg.toDouble())
                    if (d.isNaN() || d.isInfinite()) throw EvalException(CalcError.OVERFLOW)
                    cleanDouble(d)
                }
                "ln" -> {
                    if (arg <= BigDecimal.ZERO) throw EvalException(CalcError.INVALID_DOMAIN)
                    val d = ln(arg.toDouble())
                    if (d.isNaN() || d.isInfinite()) throw EvalException(CalcError.OVERFLOW)
                    cleanDouble(d)
                }
                "sin" -> cleanDouble(sin(toRadians(arg)))
                "cos" -> cleanDouble(cos(toRadians(arg)))
                "tan" -> {
                    if (angleUnit == AngleUnit.DEG) {
                        val mod = arg.remainder(BigDecimal("180")).abs()
                        if (mod.compareTo(BigDecimal("90")) == 0) throw EvalException(CalcError.INVALID_DOMAIN)
                    }
                    val rad = toRadians(arg)
                    if (abs(cos(rad)) < 1e-14) throw EvalException(CalcError.INVALID_DOMAIN)
                    cleanDouble(tan(rad))
                }
                else -> throw EvalException(CalcError.SYNTAX_ERROR)
            }
        }

        private fun toRadians(arg: BigDecimal): Double =
            if (angleUnit == AngleUnit.DEG) arg.toDouble() * PI / 180.0 else arg.toDouble()

        private fun cleanDouble(value: Double): BigDecimal {
            if (abs(value) < 1e-14) return BigDecimal.ZERO
            return BigDecimal.valueOf(value).round(MathContext(12, RoundingMode.HALF_UP)).stripTrailingZeros()
        }
    }
}
