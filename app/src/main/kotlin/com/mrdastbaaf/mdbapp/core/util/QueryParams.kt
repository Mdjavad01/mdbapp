package com.mrdastbaaf.mdbapp.core.util

import java.net.URLDecoder

/**
 * Parameters of a payment callback URL.
 *
 * The callback is `…/#/payment/callback?orderId=…&cb_token=…&trackId=…`, so the
 * parameters live **after the fragment** and `Uri.getQueryParameter` cannot see
 * them — it only reads the query before `#`. Parsing the substring by hand is
 * the reliable option, and it is shared by every screen that settles a payment
 * (the shop checkout and, since 1.7.5, a single course).
 */
fun queryParams(url: String): Map<String, String> =
    url.substringAfter('?', "")
        .split('&')
        .mapNotNull { part ->
            val separator = part.indexOf('=')
            if (separator <= 0) {
                null
            } else {
                val key = part.substring(0, separator)
                val value = runCatching {
                    URLDecoder.decode(part.substring(separator + 1), "UTF-8")
                }.getOrDefault(part.substring(separator + 1))
                key to value
            }
        }
        .toMap()
