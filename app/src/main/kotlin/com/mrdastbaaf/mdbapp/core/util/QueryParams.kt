package com.mrdastbaaf.mdbapp.core.util

import java.net.URLDecoder

/**
 * Parameters of a payment callback URL.
 *
 * The bridge builds the callback as
 * `…/#/payment/callback?orderId=…&cb_token=…` and Zibal appends its own
 * `trackId`/`success`/`status`/`orderId`. Zibal has been seen to append them in
 * three different shapes, and every one of them must parse to the same map:
 *
 *  1. inside the fragment with `&`  → `#/payment/callback?orderId=..&cb_token=..&trackId=..&success=1`
 *  2. glued into the fragment with `?` → `#/payment/callback?orderId=..&cb_token=..?trackId=..&success=1`
 *  3. into the real query, before `#` (URL + searchParams) →
 *     `/?trackId=..&success=1&status=2&orderId=MD-19983#/payment/callback?orderId=..&cb_token=..`
 *
 * `Uri.getQueryParameter` only reads the query before `#`, and a naive
 * `substringAfter('?')` breaks on shape 2 (cb_token becomes `abc?trackId=..`)
 * and shape 3 (the hash callback path leaks into the last value). So the
 * fragment query is parsed first, the real query second, both split on `&` and
 * `?`, and the first value of each key wins — the same rule as the web client's
 * `detectZibalCallback`. The fragment comes first on purpose: `orderId` in the
 * fragment is our own order id, the one in the real query is Zibal's echo of
 * the order number.
 */
fun queryParams(url: String): Map<String, String> {
    val result = LinkedHashMap<String, String>()

    fun parse(raw: String) {
        raw.split('&', '?').forEach { part ->
            val separator = part.indexOf('=')
            if (separator > 0) {
                val key = part.substring(0, separator)
                val value = runCatching {
                    URLDecoder.decode(part.substring(separator + 1), "UTF-8")
                }.getOrDefault(part.substring(separator + 1))
                if (!result.containsKey(key)) result[key] = value
            }
        }
    }

    val hashIndex = url.indexOf('#')
    if (hashIndex >= 0) {
        val fragment = url.substring(hashIndex + 1)
        val queryStart = fragment.indexOf('?')
        if (queryStart >= 0) parse(fragment.substring(queryStart + 1))
    }

    val beforeHash = if (hashIndex >= 0) url.substring(0, hashIndex) else url
    val searchStart = beforeHash.indexOf('?')
    if (searchStart >= 0) parse(beforeHash.substring(searchStart + 1))

    return result
}
