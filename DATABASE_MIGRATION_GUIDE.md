# Database Migration Guide

## Issue: Notes Disappearing After Changes

### Root Cause
Your notes disappeared because the app was using **destructive migration** (`fallbackToDestructiveMigration()`), which completely deletes and recreates the database when schema changes occur.

### What Happened
1. **Inconsistent Database Names**: The app had two different database names:
   - `AppDatabase.kt`: "app_database"
   - `AIModule.kt`: "ai_learning_database"
   
2. **Destructive Migration**: When schema changes occurred (version bumps), Room deleted all existing data instead of preserving it.

### Fixes Applied
1. ✅ **Fixed Database Name Consistency**: Both files now use "app_database"
2. ✅ **Added Migration Support**: Implemented `MIGRATION_1_2` to handle schema changes
3. ✅ **Preserved Fallback**: Kept destructive migration as last resort only

### How to Prevent Future Data Loss

#### 1. Always Add Migrations for Schema Changes
When you modify the database schema (add/remove columns, change types), create a migration:

```kotlin
val MIGRATION_X_Y = object : Migration(X, Y) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // Add your schema changes here
        database.execSQL("ALTER TABLE ai_learning_notes ADD COLUMN new_field TEXT")
    }
}
```

#### 2. Update Database Version
In `AppDatabase.kt`, increment the version number:
```kotlin
@Database(
    entities = [AILearningNoteEntity::class],
    version = 3, // Increment this
    exportSchema = false
)
```

#### 3. Register the Migration
Add the migration to both database configurations:
```kotlin
.addMigrations(MIGRATION_1_2, MIGRATION_2_3) // Add new migrations here
```

### Best Practices for Future Changes

1. **Test Migrations**: Always test with existing data before deploying
2. **Export Schema**: Set `exportSchema = true` in production to track changes
3. **Backup Strategy**: Consider implementing data export/import functionality
4. **Version Control**: Keep migration files in version control
5. **Documentation**: Document what each migration does

### Recovery Options
Unfortunately, the previous notes cannot be recovered as they were permanently deleted by the destructive migration. However, the fixes above will prevent this from happening again.

### Example: Adding a New Field
If you want to add a new field to notes:

1. **Update Entity**:
```kotlin
@Entity(tableName = "ai_learning_notes")
data class AILearningNoteEntity(
    // existing fields...
    val newField: String? = null // Add new field
)
```

2. **Create Migration**:
```kotlin
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE ai_learning_notes ADD COLUMN newField TEXT")
    }
}
```

3. **Update Version**: Change version to 3 in `@Database`
4. **Register Migration**: Add to `.addMigrations()`

This way, existing notes will be preserved and the new field will be added safely.