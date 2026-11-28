package com.jrlabs.baura.data.repository

import com.jrlabs.baura.data.model.User
import com.jrlabs.baura.data.remote.UserService
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * UserRepository - User data repository
 */
@Singleton
class UserRepository @Inject constructor(
    private val userService: UserService
) {
    fun getCurrentUserFlow(): Flow<User?> = userService.getCurrentUserFlow()

    suspend fun getCurrentUser(): User? = userService.getCurrentUser()

    suspend fun updateUser(
        displayName: String? = null,
        photoUrl: String? = null
    ): Result<Unit> {
        return userService.updateUser(displayName, photoUrl)
    }

    suspend fun getUserById(userId: String): User? = userService.getUserById(userId)
}
