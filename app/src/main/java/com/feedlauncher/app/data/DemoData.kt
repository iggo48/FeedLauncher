package com.feedlauncher.app.data

import com.feedlauncher.app.FeedLauncherApplication.Companion.str
import com.feedlauncher.app.R

object DemoData {
    val subscriptions: List<FeedSubscription>
        get() {
            val catTech = FeedCategory("user/-/label/Tech", str(R.string.demo_cat_tech), 2)
            val catHomelab = FeedCategory("user/-/label/Homelab", str(R.string.demo_cat_homelab), 2)
            val catScience = FeedCategory("user/-/label/Science", str(R.string.demo_cat_science), 1)
            return listOf(
                FeedSubscription(
                    id = "feed/demo-1",
                    title = "Security Weekly",
                    url = "https://security.example/feed/",
                    htmlUrl = "https://security.example",
                    iconUrl = null,
                    categories = listOf(catTech),
                    unreadCount = 2
                ),
                FeedSubscription(
                    id = "feed/demo-2",
                    title = "Proxmox Homelab",
                    url = "https://homelab.example/rss",
                    htmlUrl = "https://homelab.example",
                    iconUrl = null,
                    categories = listOf(catHomelab),
                    unreadCount = 2
                ),
                FeedSubscription(
                    id = "feed/demo-3",
                    title = "Science Daily",
                    url = "https://science.example/rss.xml",
                    htmlUrl = "https://science.example",
                    iconUrl = null,
                    categories = listOf(catScience),
                    unreadCount = 1
                )
            )
        }

    fun articles(): List<Article> {
        val now = System.currentTimeMillis() / 1000L
        return listOf(
            Article(
                id = "demo-item-1",
                title = str(R.string.demo_art1_title),
                link = "https://homelab.example/freshrss-proxmox",
                domain = "homelab.example",
                author = "Homelab",
                sourceTitle = "Proxmox Homelab",
                sourceId = "feed/demo-2",
                sourceIconUrl = null,
                publishedSeconds = now - 900,
                snippet = str(R.string.demo_art1_snippet),
                htmlContent = str(R.string.demo_art1_html),
                imageUrl = "https://images.unsplash.com/photo-1558494949-ef010cbdcc31?auto=format&fit=crop&w=1000&q=80",
                isRead = false
            ),
            Article(
                id = "demo-item-2",
                title = str(R.string.demo_art2_title),
                link = "https://security.example/post/phishing-parcels",
                domain = "security.example",
                author = str(R.string.demo_art2_author),
                sourceTitle = "Security Weekly",
                sourceId = "feed/demo-1",
                sourceIconUrl = null,
                publishedSeconds = now - 5400,
                snippet = str(R.string.demo_art2_snippet),
                htmlContent = str(R.string.demo_art2_html),
                imageUrl = "https://images.unsplash.com/photo-1563986768609-322da13575f3?auto=format&fit=crop&w=1000&q=80",
                isRead = false
            ),
            Article(
                id = "demo-item-3",
                title = str(R.string.demo_art3_title),
                link = "https://science.example/news/exoplanet-resonance",
                domain = "science.example",
                author = "Science News",
                sourceTitle = "Science Daily",
                sourceId = "feed/demo-3",
                sourceIconUrl = null,
                publishedSeconds = now - 18000,
                snippet = str(R.string.demo_art3_snippet),
                htmlContent = str(R.string.demo_art3_html),
                imageUrl = "https://images.unsplash.com/photo-1462331940025-496dfbfc7564?auto=format&fit=crop&w=1000&q=80",
                isRead = true
            )
        )
    }
}
