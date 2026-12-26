package com.myfeed.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.util.UUID

class FeedViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = PostStorage(application)

    /** Newest first. */
    var posts by mutableStateOf(storage.load())
        private set

    var randomPost by mutableStateOf<Post?>(null)
        private set

    fun add(text: String) {
        val post = Post(UUID.randomUUID().toString(), text.trim(), System.currentTimeMillis())
        update(listOf(post) + posts)
    }

    fun edit(id: String, text: String) = change(id) { it.copy(text = text.trim()) }

    fun addFollowUp(id: String, text: String) = change(id) {
        it.copy(followUps = it.followUps + FollowUp(text.trim(), System.currentTimeMillis()))
    }

    fun delete(id: String) = update(posts.filterNot { it.id == id })

    fun shuffle() {
        val others = posts.filterNot { it.id == randomPost?.id }
        randomPost = others.randomOrNull() ?: posts.firstOrNull()
    }

    private fun change(id: String, transform: (Post) -> Post) =
        update(posts.map { if (it.id == id) transform(it) else it })

    private fun update(newPosts: List<Post>) {
        posts = newPosts
        storage.save(newPosts)
        randomPost = newPosts.find { it.id == randomPost?.id }
    }
}
