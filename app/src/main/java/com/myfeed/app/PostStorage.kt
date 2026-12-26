package com.myfeed.app

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Keeps all posts in one JSON file in the app's private storage. */
class PostStorage(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "posts.json"))

    fun load(): List<Post> {
        if (!file.baseFile.exists()) return emptyList()
        val array = JSONArray(file.readFully().decodeToString())
        return List(array.length()) { array.getJSONObject(it).toPost() }
    }

    fun save(posts: List<Post>) {
        val bytes = JSONArray(posts.map { it.toJson() }).toString().encodeToByteArray()
        // AtomicFile keeps the old version if the app dies mid-write.
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    private fun Post.toJson() = JSONObject()
        .put("id", id)
        .put("text", text)
        .put("createdAt", createdAt)
        .put("followUps", JSONArray(followUps.map {
            JSONObject().put("text", it.text).put("createdAt", it.createdAt)
        }))

    private fun JSONObject.toPost(): Post {
        val followUps = getJSONArray("followUps")
        return Post(
            id = getString("id"),
            text = getString("text"),
            createdAt = getLong("createdAt"),
            followUps = List(followUps.length()) {
                val item = followUps.getJSONObject(it)
                FollowUp(item.getString("text"), item.getLong("createdAt"))
            },
        )
    }
}
