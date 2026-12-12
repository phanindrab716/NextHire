package com.example.nexthire.data

import com.example.nexthire.BuildConfig
import com.google.gson.annotations.SerializedName
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query

// The response containing the matching jobs.
data class AdzunaResponse(
    val results: List<AdzunaJob>? = null,
    val count: Int? = null
)

// Information about one job.
data class AdzunaJob(
    val id: String? = null,
    val title: String? = null,
    val description: String? = null,
    val company: AdzunaCompany? = null,
    val location: AdzunaLocation? = null,

    @SerializedName("redirect_url")
    val applyUrl: String? = null,

    @SerializedName("salary_min")
    val minimumSalary: Double? = null,

    @SerializedName("salary_max")
    val maximumSalary: Double? = null
)

data class AdzunaCompany(
    @SerializedName("display_name")
    val name: String? = null
)

data class AdzunaLocation(
    @SerializedName("display_name")
    val name: String? = null
)

// Defines the request sent to Adzuna.
interface AdzunaApi {

    @Headers("Accept: application/json")
    @GET("v1/api/jobs/gb/search/{page}")
    fun searchJobs(
        @Path("page") page: Int = 1,

        @Query("app_id")
        appId: String = BuildConfig.ADZUNA_APP_ID,

        @Query("app_key")
        apiKey: String = BuildConfig.ADZUNA_API_KEY,

        @Query("what")
        keywords: String? = null,

        @Query("where")
        location: String? = null,

        @Query("results_per_page")
        resultsPerPage: Int = 20
    ): Call<AdzunaResponse>
}

// Creates one reusable API connection.
object AdzunaClient {

    val api: AdzunaApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.adzuna.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AdzunaApi::class.java)
    }
}