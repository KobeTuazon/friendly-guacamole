package com.myfeed.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.util.UUID
import kotlin.random.Random

data class RemovedPost(val post: Post, val index: Int)

class FeedViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = PostStorage(application)

    /** Newest first. */
    var posts by mutableStateOf(storage.load())
        private set

    var removed by mutableStateOf<RemovedPost?>(null)
        private set

    private var seed by mutableIntStateOf(Random.nextInt())

    /** Posts added since the last shuffle. They stay on top of the feed. */
    private var freshIds by mutableStateOf(emptyList<String>())

    /** Just-added posts first, then everything else in random order. */
    val feed: List<Post>
        get() {
            val (fresh, others) = posts.partition { it.id in freshIds }
            return fresh + others.sortedBy { Random(it.id.hashCode() xor seed).nextInt() }
        }

    fun shuffle() {
        seed = Random.nextInt()
        freshIds = emptyList()
    }

    fun add(text: String) {
        val post = Post(UUID.randomUUID().toString(), text.trim(), System.currentTimeMillis())
        freshIds = freshIds + post.id
        update(listOf(post) + posts)
    }

    fun edit(id: String, text: String) = change(id) { it.copy(text = text.trim()) }

    fun addFollowUp(id: String, text: String) = change(id) {
        it.copy(followUps = it.followUps + FollowUp(text.trim(), System.currentTimeMillis()))
    }

    fun delete(id: String) {
        val index = posts.indexOfFirst { it.id == id }
        if (index < 0) return
        removed = RemovedPost(posts[index], index)
        update(posts.filterNot { it.id == id })
    }

    fun undoDelete() {
        val last = removed ?: return
        update(posts.toMutableList().apply { add(last.index.coerceAtMost(size), last.post) })
        removed = null
    }

    fun forgetRemoved() {
        removed = null
    }

    private fun change(id: String, transform: (Post) -> Post) =
        update(posts.map { if (it.id == id) transform(it) else it })

    private fun update(newPosts: List<Post>) {
        posts = newPosts
        storage.save(newPosts)
    }
}
