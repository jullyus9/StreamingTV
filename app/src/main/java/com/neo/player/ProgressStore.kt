package com.neo.player
import android.content.Context
object ProgressStore{
 private const val PREFS="neo_progress"
 fun save(c:Context,url:String,pos:Long,duration:Long){if(url.isBlank()||duration<=0L||pos<10000L||pos>=duration-15000L)return;c.getSharedPreferences(PREFS,0).edit().putLong(url,pos).apply()}
 fun get(c:Context,url:String):Long=c.getSharedPreferences(PREFS,0).getLong(url,0L)
 fun clear(c:Context,url:String){c.getSharedPreferences(PREFS,0).edit().remove(url).apply()}
}