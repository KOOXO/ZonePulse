package com.zonepulse.app.`data`

import androidx.room.migration.Migration
import androidx.room.util.foreignKeyCheck
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import javax.`annotation`.processing.Generated
import kotlin.Suppress

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
internal class ZonePulseDatabase_AutoMigration_6_7_Impl : Migration {
  public constructor() : super(6, 7)

  public override fun migrate(connection: SQLiteConnection) {
    connection.execSQL("CREATE TABLE IF NOT EXISTS `map_zones` (`id` TEXT NOT NULL, `mapId` TEXT NOT NULL, `modeId` TEXT NOT NULL, `layerId` TEXT NOT NULL, `name` TEXT NOT NULL, `zoneType` TEXT NOT NULL, `shapeType` TEXT NOT NULL, `geometryJson` TEXT NOT NULL, `centerX` REAL, `centerY` REAL, `radius` REAL, `colorToken` TEXT NOT NULL, `notes` TEXT NOT NULL, `sourceId` TEXT, `verificationStatus` TEXT NOT NULL, `dataOrigin` TEXT NOT NULL, `patchId` TEXT NOT NULL, `updatedAt` TEXT NOT NULL, `dataVersion` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`mapId`) REFERENCES `game_maps`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`sourceId`) REFERENCES `content_sources`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_map_zones_mapId_modeId_layerId` ON `map_zones` (`mapId`, `modeId`, `layerId`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_map_zones_modeId_zoneType` ON `map_zones` (`modeId`, `zoneType`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_map_zones_sourceId` ON `map_zones` (`sourceId`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_map_zones_dataOrigin_verificationStatus` ON `map_zones` (`dataOrigin`, `verificationStatus`)")
    connection.execSQL("CREATE TABLE IF NOT EXISTS `_new_game_maps` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `modeId` TEXT NOT NULL, `description` TEXT NOT NULL, `sourceId` TEXT NOT NULL, `dataVersion` INTEGER NOT NULL, `availabilityStatus` TEXT NOT NULL DEFAULT 'ACTIVE', PRIMARY KEY(`id`), FOREIGN KEY(`sourceId`) REFERENCES `content_sources`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
    connection.execSQL("INSERT INTO `_new_game_maps` (`id`,`name`,`modeId`,`description`,`sourceId`,`dataVersion`) SELECT `id`,`name`,`modeId`,`description`,`sourceId`,`dataVersion` FROM `game_maps`")
    connection.execSQL("DROP TABLE `game_maps`")
    connection.execSQL("ALTER TABLE `_new_game_maps` RENAME TO `game_maps`")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_game_maps_modeId` ON `game_maps` (`modeId`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_game_maps_sourceId` ON `game_maps` (`sourceId`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_game_maps_availabilityStatus` ON `game_maps` (`availabilityStatus`)")
    connection.execSQL("CREATE TABLE IF NOT EXISTS `_new_pois` (`id` TEXT NOT NULL, `mapId` TEXT NOT NULL, `modeId` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `sector` TEXT NOT NULL, `normalizedX` REAL, `normalizedY` REAL, `sourceId` TEXT, `verificationStatus` TEXT NOT NULL, `dataOrigin` TEXT NOT NULL, `patchId` TEXT NOT NULL, `dataVersion` INTEGER NOT NULL, `layerId` TEXT NOT NULL DEFAULT 'surface', `subCategory` TEXT NOT NULL DEFAULT '', `notes` TEXT NOT NULL DEFAULT '', `updatedAt` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`id`), FOREIGN KEY(`mapId`) REFERENCES `game_maps`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`sourceId`) REFERENCES `content_sources`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
    connection.execSQL("INSERT INTO `_new_pois` (`id`,`mapId`,`modeId`,`name`,`category`,`sector`,`normalizedX`,`normalizedY`,`sourceId`,`verificationStatus`,`dataOrigin`,`patchId`,`dataVersion`) SELECT `id`,`mapId`,`modeId`,`name`,`category`,`sector`,`normalizedX`,`normalizedY`,`sourceId`,`verificationStatus`,`dataOrigin`,`patchId`,`dataVersion` FROM `pois`")
    connection.execSQL("DROP TABLE `pois`")
    connection.execSQL("ALTER TABLE `_new_pois` RENAME TO `pois`")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_pois_mapId_modeId` ON `pois` (`mapId`, `modeId`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_pois_mapId_modeId_layerId` ON `pois` (`mapId`, `modeId`, `layerId`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_pois_modeId_category` ON `pois` (`modeId`, `category`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_pois_sourceId` ON `pois` (`sourceId`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_pois_dataOrigin_verificationStatus` ON `pois` (`dataOrigin`, `verificationStatus`)")
    foreignKeyCheck(connection, "game_maps")
    foreignKeyCheck(connection, "pois")
  }
}
