package com.example.musicpi

import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.entity.License
import kotlin.test.Test
import kotlin.test.assertEquals

class LicensesTest {
    private val apache = License("Apache License 2.0", null, null, "Apache-2.0", "text", "Apache-2.0")
    private val bsd = License("BSD 3-Clause", null, null, "BSD-3-Clause", "text", "BSD-3-Clause")

    private fun library(id: String, vararg licenses: License, targets: Set<String> = setOf("android")) =
        Library(id, "1.0", id.substringAfter(':'), null, null, emptyList(), null, null, licenses.toSet(), emptySet(), null, targets)

    private fun grouped(vararg libraries: Library) = byProject(libraries.toList())

    @Test
    fun modulesOfOneProjectBecomeOneEntry() {
        val result = grouped(
            library("io.ktor:ktor-http", apache),
            library("io.ktor:ktor-client-core", apache, targets = setOf("metadata")),
        )
        val ktor = result.single()
        assertEquals("Ktor", ktor.name)
        assertEquals(setOf(apache), ktor.licenses)
        assertEquals(setOf("android", "metadata"), ktor.targets)
    }

    @Test
    fun aModuleUnderAnotherLicenseKeepsItsOwnEntry() {
        val result = grouped(
            library("androidx.core:core", apache),
            library("androidx.datastore:datastore-preferences-external-protobuf", bsd),
            library("androidx.activity:activity", apache),
        )
        assertEquals(2, result.size)
        assertEquals("datastore-preferences-external-protobuf", result.single { bsd in it.licenses }.name, "keeps its own name")
        assertEquals("Android Jetpack (AndroidX)", result.single { apache in it.licenses }.name)
    }

    @Test
    fun jetpackComposeIsNotHiddenInAndroidXNorMixedWithComposeMultiplatform() {
        val names = grouped(
            library("androidx.compose.ui:ui", apache),
            library("androidx.compose.ui:ui-unit", apache),
            library("androidx.core:core", apache),
            library("androidx.core:core-ktx", apache),
            library("org.jetbrains.compose.ui:ui", apache),
            library("org.jetbrains.androidx.lifecycle:lifecycle-common", apache),
        ).map { it.name }
        assertEquals(listOf("Android Jetpack (AndroidX)", "Compose Multiplatform", "Jetpack Compose"), names)
    }

    @Test
    fun aLibraryAloneStaysAsItIs() {
        val reorderable = library("sh.calvin.reorderable:reorderable", apache)
        val coroutines = library("org.jetbrains.kotlinx:kotlinx-coroutines-core", apache)
        assertEquals(listOf(coroutines, reorderable), grouped(reorderable, coroutines))
    }

    @Test
    fun nothingGetsLost() {
        val ids = listOf("io.ktor:ktor-io", "io.ktor:ktor-utils", "androidx.core:core", "com.charleskorn.kaml:kaml",
            "org.jetbrains.kotlinx:kotlinx-coroutines-core", "org.jetbrains.kotlinx:kotlinx-serialization-json")
        val names = grouped(*ids.map { library(it, apache) }.toTypedArray()).map { it.name }
        // Two Ktor modules become one entry; a module alone keeps its own name.
        assertEquals(listOf("core", "kaml", "kotlinx-coroutines-core", "kotlinx-serialization-json", "Ktor"), names)
    }
}
