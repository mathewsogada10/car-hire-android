package ke.carhire

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities =
        [
            LocalRecord::class,
            Operation::class,
            Evidence::class,
            Meta::class,
            LocalAttachment::class,
        ],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
    exportSchema = true,
)
abstract class CarDatabase : RoomDatabase() {
    abstract fun dao(): CarDao
}
