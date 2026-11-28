package com.parsaapps.nichmarket.data.model
import kotlinx.serialization.Serializable
@Serializable enum class AppTheme { SYSTEM, LIGHT, DARK }
@Serializable data class AppSettings(val theme:AppTheme=AppTheme.SYSTEM,val largeText:Boolean=false,val autoAdvance:Boolean=false,val hideTimer:Boolean=false,val dailyGoal:Int=10,val reduceMotion:Boolean=false)
