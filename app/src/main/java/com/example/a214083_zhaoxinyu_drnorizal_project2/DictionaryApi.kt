package com.example.a214083_zhaoxinyu_drnorizal_project2

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path

// 1. 解析 API JSON 返回值的数据模型
data class DictionaryEntry(
    val word: String = "",
    val phonetic: String? = null,
    val meanings: List<Meaning> = emptyList()
)

data class Meaning(
    val partOfSpeech: String = "",
    val definitions: List<DefinitionItem> = emptyList()
)

data class DefinitionItem(
    val definition: String = ""
)

// 2. Retrofit 接口定义
interface DictionaryApiService {
    @GET("api/v2/entries/en/{word}")
    suspend fun getWordDefinition(@Path("word") word: String): List<DictionaryEntry>
}

// 3. Retrofit 单例实例
object DictionaryRetrofit {
    private const val BASE_URL = "https://api.dictionaryapi.dev/"

    val api: DictionaryApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DictionaryApiService::class.java)
    }
}