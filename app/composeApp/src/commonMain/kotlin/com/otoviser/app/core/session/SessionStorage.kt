package com.otoviser.app.core.session

/** Persists the serialised session; platform implementations keep it encrypted at rest. */
interface SessionStorage {
    fun read(): String?
    fun write(value: String)
    fun clear()
}
