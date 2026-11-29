package com.lockedin.app.util

object Quotes {
    val all = listOf(
        "Discipline is choosing between what you want now and what you want most.",
        "Where your attention goes, your life goes.",
        "You don't need more time — you need fewer tabs open in your mind.",
        "Small daily improvements are the key to staggering long-term results.",
        "The successful warrior is the average person with laser-like focus.",
        "Scrolling won't build the life you keep imagining.",
        "Attention is the rarest and purest form of generosity.",
        "Deep work is the superpower of the 21st century.",
        "Distraction is the enemy of greatness.",
        "One hour of focus beats eight hours of distracted effort.",
        "The phone is a slot machine you carry in your pocket.",
        "Future you is watching what present you does next.",
        "Motivation gets you going, discipline keeps you growing.",
        "If it doesn't move you forward, it's just noise.",
        "Be where your feet are.",
        "Focus is a muscle. This rep counts.",
        "Nothing worth having comes from a feed.",
        "Protect your attention like your life depends on it — it kind of does.",
        "Boredom is where ideas are born. Stay a little longer.",
        "You are what you pay attention to.",
    )

    fun random(): String = all.random()
}
