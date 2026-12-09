package com.seniorenlauncher.data.api

import retrofit2.http.GET

interface GitHubService {
    @GET("repos/PiexlPuck/ClearHome/releases/latest")
    suspend fun getLatestRelease(): GitHubRelease
}
