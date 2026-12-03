package app.cardkeep.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MilestoneDao {
    @Query("SELECT * FROM card_fees") fun observeFees(): Flow<List<CardFee>>
    @Query("SELECT * FROM milestones ORDER BY id") fun observeMilestones(): Flow<List<Milestone>>
    @Query("SELECT * FROM card_fees") suspend fun fees(): List<CardFee>
    @Query("SELECT * FROM milestones ORDER BY id") suspend fun milestones(): List<Milestone>
    @Upsert suspend fun upsertFee(f: CardFee)
    @Upsert suspend fun upsertMilestone(m: Milestone): Long
    @Delete suspend fun deleteMilestone(m: Milestone)
    @Upsert suspend fun putFees(v: List<CardFee>)
    @Upsert suspend fun putMilestones(v: List<Milestone>)
    @Query("DELETE FROM card_fees") suspend fun clearFees()
    @Query("DELETE FROM milestones") suspend fun clearMilestones()
}
