package net.nexus.app.data

/**
 * The account's NEXUS servers (from the handshake, or the subscription URL as a fallback) live in
 * ONE provider with a fixed id. Every sync goes through [withNexus], so:
 *  - server ids and ping results survive refreshes (matched by name), whichever source they came from;
 *  - there is never a second NEXUS group next to the first one.
 */
object NexusSync {
    const val PROVIDER_ID = "nexus_provider"

    /** The account's own provider, or a subscription-URL provider that belongs to NEXUS. */
    fun isNexus(p: Provider): Boolean =
        p.id == PROVIDER_ID || ApiHosts.isNexusSubUrl(p.url) ||
            (!p.isLocal && p.name.contains("NEXUS", ignoreCase = true))

    /** Keeps ids (and therefore the selected server) and ping values of servers that are still there. */
    fun mergeServers(old: List<Server>, new: List<Server>): List<Server> {
        val pool = old.toMutableList()
        // Exact name first, then the same name without flags/punctuation: the handshake and the
        // subscription URL spell the same node slightly differently ("🇩🇪 Германия LTE #1" vs "Германия LTE 1").
        val exact = new.map { n -> pool.firstOrNull { it.name == n.name }?.also { pool.remove(it) } }
        return new.mapIndexed { i, n ->
            val match = exact[i] ?: pool.firstOrNull { normName(it.name) == normName(n.name) }?.also { pool.remove(it) }
            if (match != null) n.copy(
                id = match.id, pingMs = match.pingMs,
                // Direct subscription refreshes do not include the owner's tab settings.
                tabs = n.tabs ?: match.tabs,
            ) else n
        }
    }

    /**
     * A stand-in for a picked server that is no longer in the list: the same name (exact, then without
     * flags/punctuation), failing that the same group, so an LTE pick never silently becomes a Wi-Fi
     * server (and the other way round).
     */
    fun replacementFor(all: List<Server>, lastName: String?, lastWl: Boolean): Server? =
        all.firstOrNull { lastName != null && it.name == lastName }
            ?: all.firstOrNull { lastName != null && normName(it.name) == normName(lastName) }
            ?: all.firstOrNull { Store.isWlBypass(it) == lastWl }
            ?: all.firstOrNull { !Store.isWlBypass(it) } ?: all.firstOrNull()

    /** Server name without emoji, flags and punctuation, lower-cased ("🇩🇪 Германия LTE #1" -> "германия lte 1"). */
    fun normName(name: String): String =
        name.lowercase().replace(Regex("""[^\p{L}\p{N}]+"""), " ").trim()

    /**
     * Like [withNexus], but for a fallback source (subscription URL) that may lack some nodes the
     * handshake had: the server the user picked stays in the list instead of vanishing, so the
     * selection never falls back to a different server on its own.
     */
    fun keepSelected(list: List<Provider>, merged: List<Provider>, selectedId: String?): List<Provider> {
        if (selectedId == null) return merged
        if (merged.any { p -> p.servers.any { it.id == selectedId } }) return merged
        val sel = list.filter(::isNexus).flatMap { it.servers }.firstOrNull { it.id == selectedId } ?: return merged
        return merged.map { p -> if (p.id == PROVIDER_ID) p.copy(servers = p.servers + sel) else p }
    }

    /** [list] with the NEXUS group replaced by [servers] (merged with the previous ones). */
    fun withNexus(
        list: List<Provider>,
        servers: List<Server>,
        upload: Long,
        download: Long,
        total: Long,
        expireAt: Long,
        now: Long = System.currentTimeMillis(),
    ): List<Provider> {
        val old = list.filter(::isNexus)
        val previous = old.firstOrNull { it.id == PROVIDER_ID } ?: old.firstOrNull()
        val provider = Provider(
            id = PROVIDER_ID,
            name = "NEXUS",
            servers = mergeServers(old.flatMap { it.servers }, servers),
            upload = upload,
            download = download,
            total = total,
            expireAt = expireAt,
            updatedAt = now,
            expanded = previous?.expanded ?: true,
        )
        return listOf(provider) + list.filterNot(::isNexus)
    }

    /** [list] without any NEXUS servers (subscription expired, or logged out). */
    fun withoutNexus(list: List<Provider>): List<Provider> = list.filterNot(::isNexus)
}
