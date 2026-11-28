package com.parsaapps.nichmarket.data.model
import kotlinx.serialization.Serializable
@Serializable data class PlanDay(val day:String,val questionTarget:Int,val focusSubjects:List<String> = emptyList())
@Serializable data class WeeklyStudyPlan(val dailyQuestionGoal:Int=10,val dailyMinutes:Int=30,val focusSubjects:List<String> = emptyList(),val days:List<PlanDay> = emptyList(),val createdAtEpochMs:Long=System.currentTimeMillis())
@Serializable data class UserBackup(val schemaVersion:Int=1,val exportedAtEpochMs:Long=System.currentTimeMillis(),val bookmarks:List<String> = emptyList(),val results:List<ExamResult> = emptyList(),val reviewItems:List<com.parsaapps.nichmarket.data.analysis.ReviewItem> = emptyList(),val settings:AppSettings=AppSettings(),val weeklyPlan:WeeklyStudyPlan?=null,val customPacks:List<QuestionPack> = emptyList())
