package app.desprocrastina.core

data class SocialApp(val label: String, val pkg: String, val defaultOn: Boolean = true)

/** Redes sociais conhecidas. Nomes de pacote do Android. */
val KNOWN_APPS = listOf(
    SocialApp("TikTok", "com.zhiliaoapp.musically"),
    SocialApp("TikTok (outras regiões)", "com.ss.android.ugc.trill"),
    SocialApp("Instagram", "com.instagram.android"),
    SocialApp("Threads", "com.instagram.barcelona"),
    SocialApp("Facebook", "com.facebook.katana"),
    SocialApp("X (Twitter)", "com.twitter.android"),
    SocialApp("Kwai", "com.kwai.video"),
    SocialApp("Reddit", "com.reddit.frontpage"),
    SocialApp("Snapchat", "com.snapchat.android"),
    SocialApp("Pinterest", "com.pinterest", defaultOn = false),
    SocialApp("YouTube", "com.google.android.youtube", defaultOn = false),
)
