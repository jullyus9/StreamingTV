package com.neo.player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
class M3uParserTest{
 @Test fun parsesAndClassifies(){val data="""#EXTM3U
#EXTINF:-1 group-title="Filmes",Filme
https://example.test/movie.mp4
#EXTINF:-1 group-title="Kids",Desenho
https://example.test/kids.mp4
""";val result=M3uParser.parse(data);assertEquals(2,result.size);assertEquals("Filmes",result[0].category);assertEquals("Kids",result[1].category)}
 @Test fun classifiesAnimeAndSeries(){assertEquals("Animes",M3uParser.classify("Naruto","Animes"));assertEquals("Séries",M3uParser.classify("Temporada 1","Series"));assertTrue(M3uParser.parse("#EXTM3U").isEmpty())}
}