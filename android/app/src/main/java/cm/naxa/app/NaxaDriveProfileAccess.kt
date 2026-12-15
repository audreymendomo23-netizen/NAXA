package cm.naxa.app

/**
 * DRIVE-02: personal backup belongs to the authenticated identity, not its
 * currently selected business role. A fallback workspace must never confer
 * client document access or institutional export privileges.
 */
internal data class NaxaDriveProfileAccess(val clientOptions: Boolean, val institutionKind: String?)

internal fun naxaDriveProfileAccess(profile: NaxaProfile?): NaxaDriveProfileAccess? {
    if (profile == null || !profile.ageVerified || !isNaxaUuid(profile.userId)) return null
    val client = profile.role == "client" && profile.effectiveRole == "client" &&
        profile.activeWorkspace == "client"
    val institution = when {
        profile.activeWorkspace == "pharmacy" && profile.effectiveRole == "promoteur" -> "pharmacy"
        profile.activeWorkspace == "partner" && profile.effectiveRole == "owner" -> "partner"
        profile.activeWorkspace == "medical_exams" && profile.effectiveRole == "directeur" -> "medical_exams"
        else -> null
    }
    return NaxaDriveProfileAccess(client, institution)
}

internal fun requireNaxaDriveProfileSession(expected: NaxaProfile, active: NaxaProfile?) {
    require(naxaDriveProfileAccess(expected) != null && naxaDriveProfileAccess(active) != null)
    requireNotNull(active)
    require(active.userId == expected.userId && active.role == expected.role &&
        active.effectiveRole == expected.effectiveRole && active.activeWorkspace == expected.activeWorkspace &&
        active.activePharmacyId == expected.activePharmacyId && active.activePartnerId == expected.activePartnerId &&
        active.activePartnerType == expected.activePartnerType && active.activeCenterId == expected.activeCenterId)
}
