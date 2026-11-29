package com.example.mypolar.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.mypolar.data.SafetyPlan
import kotlinx.coroutines.flow.Flow

@Dao
interface SafetyPlanDao {

    @Query("SELECT * FROM safety_plan WHERE id = 0 LIMIT 1")
    fun observe(): Flow<SafetyPlan?>

    @Query("SELECT * FROM safety_plan WHERE id = 0 LIMIT 1")
    suspend fun get(): SafetyPlan?

    @Upsert
    suspend fun upsert(plan: SafetyPlan)
}
