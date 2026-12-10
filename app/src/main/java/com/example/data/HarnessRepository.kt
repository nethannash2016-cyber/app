package com.example.data

import com.example.model.HarnessDocument
import com.example.model.PlacedComponent
import com.example.model.WireConnection
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HarnessRepository(private val dao: SavedHarnessDao) {

  private val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  private val componentListAdapter = moshi.adapter<List<PlacedComponent>>(
    Types.newParameterizedType(List::class.java, PlacedComponent::class.java)
  )

  private val wireListAdapter = moshi.adapter<List<WireConnection>>(
    Types.newParameterizedType(List::class.java, WireConnection::class.java)
  )

  val savedHarnesses: Flow<List<HarnessDocument>> = dao.observeAllHarnesses().map { entities ->
    entities.mapNotNull { entity ->
      val comps = runCatching { componentListAdapter.fromJson(entity.componentsJson) }.getOrNull()
      val wires = runCatching { wireListAdapter.fromJson(entity.wiresJson) }.getOrNull()
      if (comps != null && wires != null) {
        HarnessDocument(
          id = entity.id,
          name = entity.name,
          description = entity.description,
          bikeStyle = entity.bikeStyle,
          components = comps,
          wires = wires,
        )
      } else null
    }
  }

  suspend fun saveHarness(document: HarnessDocument) {
    val entity = SavedHarnessEntity(
      id = document.id,
      name = document.name,
      description = document.description,
      bikeStyle = document.bikeStyle,
      componentsJson = componentListAdapter.toJson(document.components),
      wiresJson = wireListAdapter.toJson(document.wires),
      updatedAt = System.currentTimeMillis(),
    )
    dao.upsertHarness(entity)
  }

  suspend fun deleteHarness(id: String) {
    dao.deleteHarnessById(id)
  }
}
