package com.parsaapps.nichmarket.data

import com.parsaapps.nichmarket.data.model.QuestionPack

/** تنها مرجع تصمیم‌گیری محلی برای اجازه ورود به یک بسته آزمون. */
object PackAccessPolicy {
    fun canOpen(pack: QuestionPack?, purchasedSkus: Set<String>): Boolean {
        if (pack == null) return false
        if (pack.isFree) return true
        val sku = pack.sku?.takeIf(String::isNotBlank) ?: return false
        return sku in purchasedSkus
    }
}
