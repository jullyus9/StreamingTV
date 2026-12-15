package com.neo.player
data class MediaEntry(val name:String,val url:String,val group:String,val category:String)
object M3uParser {
 fun parse(source:String):List<MediaEntry>{
  val out=mutableListOf<MediaEntry>();var name="";var group=""
  source.lineSequence().forEach{raw->val line=raw.trim()
   if(line.startsWith("#EXTINF",true)){name=line.substringAfterLast(",","Sem título").trim();group=Regex("""group-title=["']([^"']*)["']""",RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1).orEmpty()}
   else if(line.startsWith("http://",true)||line.startsWith("https://",true)){out+=MediaEntry(name.ifBlank{line.substringAfterLast("/")},line,group,classify(name,group));name="";group=""}
  };return out
 }
 fun classify(name:String,group:String):String{val t=(name+" "+group).lowercase();return when{
  listOf("anime","animes").any{it in t}->"Animes"
  listOf("kids","infantil","criança","desenho").any{it in t}->"Kids"
  listOf("série","series","season","temporada","episódio","episode").any{it in t}->"Séries"
  listOf("filme","filmes","movie","cinema").any{it in t}->"Filmes"
  else->"TV ao vivo"
 }}
}