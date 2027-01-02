package com.metrolist.shared.utils

import coil3.intercept.Interceptor
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.SuccessResult
import com.metrolist.shared.state.ChosenCovers

/** Loads the chosen cover in place of YouTube's, and YouTube's again when the chosen one can't be loaded. Must run first. */
class ChosenCoverInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val url = request.data as? String ?: return chain.proceed()
        val chosen = ChosenCovers.urlFor(url)
        val original = if (chosen != url) url else ChosenCovers.originalFor(url) ?: return chain.proceed()
        val result = if (chosen == url) chain.proceed() else chain.withRequest(request.withCover(chosen)).proceed()
        if (result is SuccessResult) return result.copy(request = request)
        val fallback = chain.withRequest(if (original == url) request else request.withCover(original)).proceed()
        return if (fallback is SuccessResult) fallback.copy(request = request) else result
    }

    // Keys set by the caller name the other cover.
    private fun ImageRequest.withCover(cover: String): ImageRequest =
        newBuilder()
            .data(cover)
            .memoryCacheKey(null as String?)
            .diskCacheKey(null)
            .build()
}
