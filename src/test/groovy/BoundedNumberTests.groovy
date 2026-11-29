import org.moqui.rules.FactConverter
import spock.lang.Specification
import spock.lang.Timeout

/**
 * A fact's number is read bounded: 1E999999999 written out is a billion digits, stripping 100E2147483647's zeros overflows
 * an int scale (an ArithmeticException that aborted the conversion), NaN's text is no number (a NumberFormatException), and
 * a multi-MB digit string costs minutes to parse. No Moqui: numberOf is pure, and convertValue needs an ec only for a date.
 * Red by construction, not run red: numberOf is new, and before it convertValue threw on 100E2147483647 and NaN.
 */
@Timeout(10)
class BoundedNumberTests extends Specification {

    def "an unboundable value is no number to convert (case #iterationIndex)"() {
        expect:
        FactConverter.numberOf(value) == null

        where:
        value << [new BigDecimal("100E2147483647"), Double.NaN, Double.POSITIVE_INFINITY, new BigDecimal("1E999999999"),
                  new BigDecimal("1E-999999999"), "1" + ("0" * 5_000_000), new BigInteger("1" + ("0" * 400)), "1e2", "abc", null]
    }

    def "a #typeName value it cannot bound does not fit and throws nothing"() {
        expect:
        FactConverter.convertValue(null, typeName, value) == [convertedValue: null, problem: problem]

        where:
        typeName     | value                              || problem
        "Long"       | new BigDecimal("100E2147483647")   || "1.00E+2147483649 is not a whole number"
        "Long"       | Double.NaN                         || "NaN is not a whole number"
        "BigDecimal" | new BigDecimal("1E999999999")      || "1E+999999999 is not a number"
        "BigDecimal" | Double.POSITIVE_INFINITY           || "Infinity is not a number"
    }

    def "a number it cannot bound is still text"() {
        expect:
        FactConverter.convertValue(null, "String", new BigDecimal("1E999999999")) == [convertedValue: "1E+999999999", problem: null]
    }

    def "#value reads as #expected, its scale as written"() {
        expect:
        FactConverter.numberOf(value) == expected
        FactConverter.numberOf(value).scale() == scale

        where:
        value                              || expected                               | scale
        " 40.50 "                          || new BigDecimal("40.50")                | 2
        12                                 || new BigDecimal("12")                   | 0
        Long.MAX_VALUE                     || new BigDecimal(Long.MAX_VALUE)         | 0
        "1000000000000000000"              || new BigDecimal("1000000000000000000")  | 0
        "0.12345678901234567890"           || new BigDecimal("0.12345678901234567890") | 20
        new BigDecimal("0E-999999999")     || BigDecimal.ZERO                        | 0
    }
}
