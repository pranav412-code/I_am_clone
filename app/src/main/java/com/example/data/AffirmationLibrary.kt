package com.example.data

data class Category(
    val name: String,
    val description: String,
    val gradientStart: String,
    val gradientEnd: String
)

data class Affirmation(
    val id: String,
    val text: String,
    val category: String,
    val gradientStart: String,
    val gradientEnd: String
)

object AffirmationLibrary {
    // Standard categories with description metadata and gradients
    val categories = listOf(
        Category("Confidence", "Build trust in yourself and let your authentic light shine.", "#FF9966", "#FF5E62"),
        Category("Gratitude", "Notice and celebrate life's small miracles and abundances.", "#11998E", "#38EF7D"),
        Category("Health", "Feed your physical form with vitality, energy, and deep peace.", "#2193B0", "#6DD5ED"),
        Category("Love", "Cultivate compassion, patience, and tender, safe relationships.", "#EE9CA7", "#FFDDE1"),
        Category("Success", "Manifest massive focus and bold, creative execution vectors.", "#654EA3", "#EAAFC8"),
        Category("Calm", "Slow down hyperactive thoughts and anchor in peaceful stillness.", "#8360C3", "#2EBF91")
    )

    // Gradient definitions matching categories
    val categoryGradients = mapOf(
        "Confidence" to Pair("#FF9966", "#FF5E62"),
        "Gratitude" to Pair("#11998E", "#38EF7D"),
        "Health" to Pair("#2193B0", "#6DD5ED"),
        "Love" to Pair("#EE9CA7", "#FFDDE1"), // Pink/rose
        "Success" to Pair("#654EA3", "#EAAFC8"),
        "Calm" to Pair("#8360C3", "#2EBF91")
    )

    val affirmations = listOf(
        // Confidence
        Affirmation("c1", "I trust my intuition and let my authentic self shine.", "Confidence", "#FF9966", "#FF5E62"),
        Affirmation("c2", "I, [Name], carry myself with strength and quiet confidence.", "Confidence", "#FF9966", "#FF5E62"),
        Affirmation("c3", "My potential is limitless, and I stand tall in my truth.", "Confidence", "#FF9966", "#FF5E62"),
        Affirmation("c4", "I am proud of the person I, [Name], am becoming.", "Confidence", "#FF9966", "#FF5E62"),
        Affirmation("c5", "No obstacle is too large for the courage inside of me.", "Confidence", "#FF9966", "#FF5E62"),
        Affirmation("c6", "I speak my mind with clarity, intelligence, and grace.", "Confidence", "#FF9966", "#FF5E62"),
        Affirmation("c7", "I accept my flaws and honor my unique strengths.", "Confidence", "#FF9966", "#FF5E62"),
        Affirmation("c8", "I hold the power to create beautiful changes in my path.", "Confidence", "#FF9966", "#FF5E62"),
        Affirmation("c9", "I step out of my comfort zone with boldness and faith.", "Confidence", "#FF9966", "#FF5E62"),
        Affirmation("c10", "My voice matters, and my contributions are valuable.", "Confidence", "#FF9966", "#FF5E62"),
        Affirmation("c11", "I am worthy of respect, love, and major opportunities.", "Confidence", "#FF9966", "#FF5E62"),
        Affirmation("c12", "I am comfortable in my own skin, and I belong here.", "Confidence", "#FF9966", "#FF5E62"),

        // Gratitude
        Affirmation("g1", "I am grateful for this fresh breath and this new day.", "Gratitude", "#11998E", "#38EF7D"),
        Affirmation("g2", "I, [Name], notice and celebrate the tiny miracles of life.", "Gratitude", "#11998E", "#38EF7D"),
        Affirmation("g3", "My heart is aligned with the rich abundance of this moment.", "Gratitude", "#11998E", "#38EF7D"),
        Affirmation("g4", "I appreciate the simple pleasures of comfort and warmth.", "Gratitude", "#11998E", "#38EF7D"),
        Affirmation("g5", "I thank my past self for keeping going, despite and through.", "Gratitude", "#11998E", "#38EF7D"),
        Affirmation("g6", "Gratitude transforms what I have into more than enough.", "Gratitude", "#11998E", "#38EF7D"),
        Affirmation("g7", "I am thankful for the deep connections that ground me.", "Gratitude", "#11998E", "#38EF7D"),
        Affirmation("g8", "Beauty surrounds me, and my mind is open to notice it.", "Gratitude", "#11998E", "#38EF7D"),
        Affirmation("g9", "I acknowledge the lessons carried in every challenge.", "Gratitude", "#11998E", "#38EF7D"),
        Affirmation("g10", "I, [Name], find joy in the presence of those I cherish.", "Gratitude", "#11998E", "#38EF7D"),
        Affirmation("g11", "I am grateful for the peaceful moments of solitude.", "Gratitude", "#11998E", "#38EF7D"),
        Affirmation("g12", "My soul radiates gratitude for the gift of simple being.", "Gratitude", "#11998E", "#38EF7D"),

        // Health
        Affirmation("h1", "My body is a temple of vitality, vigor, and deep health.", "Health", "#2193B0", "#6DD5ED"),
        Affirmation("h2", "I, [Name], feed my body with good food, pure water, and crisp air.", "Health", "#2193B0", "#6DD5ED"),
        Affirmation("h3", "Every single cell in my body is vibrating with energy.", "Health", "#2193B0", "#6DD5ED"),
        Affirmation("h4", "I tune in to my body's wisdom and rest when needed.", "Health", "#2193B0", "#6DD5ED"),
        Affirmation("h5", "My mind is peaceful, and my nervous system is balanced.", "Health", "#2193B0", "#6DD5ED"),
        Affirmation("h6", "I am thankful for the gift of my body's natural healing power.", "Health", "#2193B0", "#6DD5ED"),
        Affirmation("h7", "With each conscious breath, I release tension and stress.", "Health", "#2193B0", "#6DD5ED"),
        Affirmation("h8", "My physical body supports me, and I treat it with respect.", "Health", "#2193B0", "#6DD5ED"),
        Affirmation("h9", "I radiate energy and feel lightweight, strong, and capable.", "Health", "#2193B0", "#6DD5ED"),
        Affirmation("h10", "I, [Name], sleep soundly and wake up completely restored.", "Health", "#2193B0", "#6DD5ED"),
        Affirmation("h11", "I honor my body's limits and nourish its incredible strength.", "Health", "#2193B0", "#6DD5ED"),
        Affirmation("h12", "My mental and physical health is my ultimate priority.", "Health", "#2193B0", "#6DD5ED"),

        // Love
        Affirmation("l1", "I am worthy of receiving deep, unconditional love.", "Love", "#EE9CA7", "#FFDDE1"),
        Affirmation("l2", "I, [Name], give love freely and accept it with open arms.", "Love", "#EE9CA7", "#FFDDE1"),
        Affirmation("l3", "My relationships are grounded in trust, respect, and joy.", "Love", "#EE9CA7", "#FFDDE1"),
        Affirmation("l4", "I attract warm, supportive, and compassionate souls.", "Love", "#EE9CA7", "#FFDDE1"),
        Affirmation("l5", "I cultivate a gentle and loving relationship with myself.", "Love", "#EE9CA7", "#FFDDE1"),
        Affirmation("l6", "My heart is open to giving and receiving tender affection.", "Love", "#EE9CA7", "#FFDDE1"),
        Affirmation("l7", "I, [Name], choose to forgive others and set myself free.", "Love", "#EE9CA7", "#FFDDE1"),
        Affirmation("l8", "I love who I am, and I honor the love that flows through me.", "Love", "#EE9CA7", "#FFDDE1"),
        Affirmation("l9", "I am surrounded by kindness and safe, stable connections.", "Love", "#EE9CA7", "#FFDDE1"),
        Affirmation("l10", "I express my love clearly and receive it with gratitude.", "Love", "#EE9CA7", "#FFDDE1"),
        Affirmation("l11", "My capacity to love and be loved grows stronger each day.", "Love", "#EE9CA7", "#FFDDE1"),
        Affirmation("l12", "I offer myself patience, mercy, and boundless compassion.", "Love", "#EE9CA7", "#FFDDE1"),

        // Success
        Affirmation("s1", "I am the architect of my life and build its foundations daily.", "Success", "#654EA3", "#EAAFC8"),
        Affirmation("s2", "I, [Name], believe in my dreams and execute them with focus.", "Success", "#654EA3", "#EAAFC8"),
        Affirmation("s3", "I attract incredible opportunities that align with my destiny.", "Success", "#654EA3", "#EAAFC8"),
        Affirmation("s4", "Every action I take brings me closer to my vision.", "Success", "#654EA3", "#EAAFC8"),
        Affirmation("s5", "I am resilient, and I convert every setback into success.", "Success", "#654EA3", "#EAAFC8"),
        Affirmation("s6", "My mind is highly focused, creative, and action-oriented.", "Success", "#654EA3", "#EAAFC8"),
        Affirmation("s7", "I, [Name], deserve to achieve my highest potential.", "Success", "#654EA3", "#EAAFC8"),
        Affirmation("s8", "Success flows to me effortlessly because I work with passion.", "Success", "#654EA3", "#EAAFC8"),
        Affirmation("s9", "I celebrate the success of others and learn from their paths.", "Success", "#654EA3", "#EAAFC8"),
        Affirmation("s10", "I am financially secure and abundant in all directions.", "Success", "#654EA3", "#EAAFC8"),
        Affirmation("s11", "My skills are growing, and I am highly talented.", "Success", "#654EA3", "#EAAFC8"),
        Affirmation("s12", "I create my own luck through alignment and preparation.", "Success", "#654EA3", "#EAAFC8"),

        // Calm
        Affirmation("k1", "I breathe in peace, and I exhale all fear and anxiety.", "Calm", "#8360C3", "#2EBF91"),
        Affirmation("k2", "I, [Name], choose stillness over noise.", "Calm", "#8360C3", "#2EBF91"),
        Affirmation("k3", "My mind is as quiet and clear as a mountain lake.", "Calm", "#8360C3", "#2EBF91"),
        Affirmation("k4", "I release control and allow life to unfold naturally.", "Calm", "#8360C3", "#2EBF91"),
        Affirmation("k5", "I am grounded in the present, safe and completely secure.", "Calm", "#8360C3", "#2EBF91"),
        Affirmation("k6", "My breath is slow, my heart is calm, my spirit is peace.", "Calm", "#8360C3", "#2EBF91"),
        Affirmation("k7", "I find comfort in the space between where I am and was.", "Calm", "#8360C3", "#2EBF91"),
        Affirmation("k8", "I, [Name], am unaffected by the chaos of the outside world.", "Calm", "#8360C3", "#2EBF91"),
        Affirmation("k9", "Peace starts with me, and I radiate it to all around.", "Calm", "#8360C3", "#2EBF91"),
        Affirmation("k10", "I slow down my thoughts and embrace this quiet stillness.", "Calm", "#8360C3", "#2EBF91"),
        Affirmation("k11", "I release all expectations and accept this moment as it is.", "Calm", "#8360C3", "#2EBF91"),
        Affirmation("k12", "My mind is peaceful, relaxed, and anchored in trust.", "Calm", "#8360C3", "#2EBF91")
    )
}
