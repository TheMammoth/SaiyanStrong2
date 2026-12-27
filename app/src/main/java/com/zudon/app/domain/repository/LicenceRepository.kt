package com.zudon.app.domain.repository

import com.zudon.app.domain.model.Licence

interface LicenceRepository {
    suspend fun getAll(): List<Licence>
}
