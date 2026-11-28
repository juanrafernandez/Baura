package com.jrlabs.baura.data.repository

import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.remote.ProfileService
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ProfileRepository - Profile data repository
 */
@Singleton
class ProfileRepository @Inject constructor(
    private val profileService: ProfileService
) {
    fun getProfilesFlow(): Flow<List<UnifiedProfile>> = profileService.getProfilesFlow()

    suspend fun getProfiles(): List<UnifiedProfile> = profileService.getProfiles()

    suspend fun getProfileById(profileId: String): UnifiedProfile? = profileService.getProfileById(profileId)

    suspend fun createProfile(profile: UnifiedProfile): Result<String> = profileService.createProfile(profile)

    suspend fun updateProfile(profile: UnifiedProfile): Result<Unit> = profileService.updateProfile(profile)

    suspend fun deleteProfile(profileId: String): Result<Unit> = profileService.deleteProfile(profileId)

    suspend fun getPersonalProfiles(): List<UnifiedProfile> = profileService.getPersonalProfiles()

    suspend fun getGiftProfiles(): List<UnifiedProfile> = profileService.getGiftProfiles()
}
