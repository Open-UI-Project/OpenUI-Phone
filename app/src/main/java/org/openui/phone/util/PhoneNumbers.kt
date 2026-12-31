package org.openui.phone.util

/**
 * Phone number comparison helpers.
 *
 * Phones store the same subscriber in many different ways: "+7 (999) 123-45-67",
 * "89991234567", "9991234567" are one and the same Russian number, while the
 * call log may contain the raw string the network reported (usually "+7999...").
 * A plain string comparison therefore "creates" a second, unknown contact for
 * every call. Everything here is pure Kotlin, no network, no libraries.
 */
object PhoneNumbers {

  /** Digits only, every separator (spaces, dashes, brackets) is dropped. */
  fun digits(number: String?): String = number.orEmpty().filter { it.isDigit() }

  /**
   * Canonical form used as a lookup key.
   *
   * Russian numbers: "8XXXXXXXXXX" and "XXXXXXXXXX" both become "+7XXXXXXXXXX".
   * Numbers of other countries keep their own digits (the country code stays
   * part of the number), so "+380501234567" is never confused with a Russian one.
   */
  fun canonical(number: String?): String {
    val d = digits(number)
    if (d.isEmpty()) return ""
    if (d.length == 11 && (d[0] == '8' || d[0] == '7')) {
      val tail = d.substring(1)
      return if (isRussianTail(tail)) "7$tail" else d
    }
    if (d.length == 10 && isRussianTail(d)) return "7$d"
    return d
  }

  /** Last 10 digits, independent of the leading 7/8. */
  fun tenKey(number: String?): String {
    val d = digits(number)
    return if (d.length >= 10) d.takeLast(10) else d
  }

  /** Last 9 digits — tolerant to a number stored without one leading digit. */
  fun nineKey(number: String?): String? {
    val d = digits(number)
    return if (d.length >= 9) d.takeLast(9) else null
  }

  /** Russian mobile numbers start with 9, city numbers with 3/4/8. */
  private fun isRussianTail(tail: String): Boolean =
    tail.length == 10 && (tail[0] == '9' || tail[0] == '3' || tail[0] == '4' || tail[0] == '8')

  /**
   * True when both strings refer to the same subscriber.
   * Handles 8/7 prefix equivalence, "+7" vs "8", and any formatting.
   */
  fun matches(first: String?, second: String?): Boolean {
    val a = digits(first)
    val b = digits(second)
    if (a.isEmpty() || b.isEmpty()) return false
    if (a == b) return true
    if (canonical(first) == canonical(second)) return true
    if (a.length >= 10 && b.length >= 10 && a.takeLast(10) == b.takeLast(10)) return true
    val nineA = nineKey(first)
    val nineB = nineKey(second)
    if (nineA != null && nineB != null && nineA == nineB) return true
    return false
  }

  /**
   * Strings worth passing to the system PhoneLookup provider. The provider is
   * picky: it only matches the exact stored format, so we try the raw value and
   * the most common Russian spellings of the same number.
   */
  fun lookupVariants(number: String?): List<String> {
    if (number.isNullOrBlank()) return emptyList()
    val result = LinkedHashSet<String>()
    result.add(number)
    val d = digits(number)
    if (d.isEmpty()) return result.toList()
    result.add(d)
    result.add("+$d")
    val ten = if (d.length >= 10) d.takeLast(10) else null
    if (ten != null) {
      result.add(ten)
      result.add("7$ten")
      result.add("8$ten")
      result.add("+7$ten")
    }
    return result.toList()
  }

  /** Pretty, readable form for display in dialogs and details screens. */
  fun format(number: String): String = number.trim()
}
