package com.goldenshine.employee.core

import kotlinx.serialization.json.Json

/**
 * One JSON reader for the whole app.
 *
 * The server returns PostgREST rows whose shape the Flutter app reads defensively (a missing
 * column must not crash a screen), so unknown keys are ignored and nulls are never invented.
 */
val GsJson: Json =
    Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        encodeDefaults = true
    }
