package com.example.musicpi

import com.mikepenz.aboutlibraries.entity.Library

/** A project that ships as many modules (Ktor, Compose, …): listed once, under its own name. */
internal class Project(val prefixes: List<String>, val name: String, val website: String)

/** Checked in order: the first project whose prefix a library's ID starts with takes it. */
internal val PROJECTS = listOf(
    Project(listOf("org.jetbrains.compose.", "org.jetbrains.androidx."), "Compose Multiplatform", "https://www.jetbrains.com/compose-multiplatform/"),
    Project(listOf("androidx.compose."), "Jetpack Compose", "https://developer.android.com/compose"),
    Project(listOf("androidx."), "Android Jetpack (AndroidX)", "https://developer.android.com/jetpack/androidx"),
    Project(listOf("io.ktor:"), "Ktor", "https://ktor.io"),
    Project(listOf("org.jetbrains.kotlin:"), "Kotlin", "https://kotlinlang.org"),
    Project(listOf("org.jetbrains.kotlinx:kotlinx-coroutines-"), "kotlinx.coroutines", "https://github.com/Kotlin/kotlinx.coroutines"),
    Project(listOf("org.jetbrains.kotlinx:kotlinx-serialization-"), "kotlinx.serialization", "https://github.com/Kotlin/kotlinx.serialization"),
    Project(listOf("org.jetbrains.kotlinx:kotlinx-io-"), "kotlinx-io", "https://github.com/Kotlin/kotlinx-io"),
    Project(listOf("com.mikepenz:aboutlibraries-"), "AboutLibraries", "https://github.com/mikepenz/AboutLibraries"),
)

/**
 * One entry per project instead of one per module. Only modules under the same licenses are put together, so a module
 * with a license of its own (like the protobuf copy inside DataStore) keeps its own entry and nothing goes unlisted.
 */
internal fun byProject(libraries: List<Library>): List<Library> =
    libraries
        .groupBy { library -> Pair(projectOf(library)?.name ?: library.uniqueId, library.licenses.map { it.hash }.toSet()) }
        .values
        .map { members ->
            // Alone (of no listed project, or under licenses of its own), a library keeps its own name.
            members.singleOrNull() ?: merged(projectOf(members.first())!!, members)
        }
        .sortedBy { it.name.lowercase() }

private fun projectOf(library: Library): Project? =
    PROJECTS.firstOrNull { project -> project.prefixes.any { library.uniqueId.startsWith(it) } }

private fun merged(project: Project, members: List<Library>): Library {
    val first = members.first()
    return first.copy(
        uniqueId = project.name,
        artifactVersion = null,
        name = project.name,
        description = null,
        website = project.website,
        scm = first.scm.takeIf { members.all { it.scm == first.scm } },
        funding = members.flatMap { it.funding }.toSet(),
        tag = null,
        targets = members.flatMap { it.targets }.toSet(),
    )
}
