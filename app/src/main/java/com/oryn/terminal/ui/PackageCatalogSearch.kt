package com.oryn.terminal.ui

import com.oryn.terminal.plugins.KlyroInstallable

/** Keeps one successful result for the same query without turning a failed retry into an empty list. */
internal data class PackageCatalogSearch(
    private val lastSuccess: Pair<Request, List<KlyroInstallable>>? = null,
    private val lastFailure: Request? = null
) {
    data class Request(val query: String, val revision: Int, val attempt: Int)

    fun resultsFor(request: Request): List<KlyroInstallable>? = lastSuccess
        ?.takeIf { (previous, results) ->
            previous.query == request.query && (previous == request || results.isNotEmpty())
        }?.second

    fun fresh(request: Request): Boolean = lastSuccess?.first == request
    fun failed(request: Request): Boolean = lastFailure == request
    fun completed(request: Request): Boolean = fresh(request) || failed(request)
    fun showsRetry(request: Request): Boolean = lastFailure?.let {
        it.query == request.query && it.revision == request.revision
    } == true

    fun succeed(request: Request, results: List<KlyroInstallable>) =
        PackageCatalogSearch(lastSuccess = request to results)

    fun fail(request: Request) = copy(lastFailure = request)
}
