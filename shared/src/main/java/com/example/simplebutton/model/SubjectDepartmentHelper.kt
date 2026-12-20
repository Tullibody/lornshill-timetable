package com.example.simplebutton.model

/**
 * Subject & Department mapping helper for Lornshill Academy.
 * Provides emoji icons for timetable display on Mobile and Wear OS.
 */
object SubjectDepartmentHelper {

    /**
     * Returns the department emoji corresponding to a given subject name.
     */
    fun getDepartmentEmoji(subjectName: String): String {
        val clean = subjectName.trim().lowercase()
        if (clean.isBlank()) return "📖"

        return when {
            // Cafe & Coffee / Misc
            clean.contains("cafe") || clean.contains("coffee") || clean.contains("misc") -> "☕"

            // Sciences (Biology, Chemistry, Physics, Laboratory Science)
            clean.contains("phys") || clean.contains("bio") || clean.contains("chem") ||
            clean.contains("sci") || clean.contains("lab") -> "🔬"

            // Mathematics & Numeracy
            clean.contains("math") || clean.contains("numeracy") || clean.contains("calc") ||
            clean.contains("algebra") -> "📐"

            // Expressive Arts (Art, Music, Drama, Photography, Creative Industries, Media)
            clean.contains("art") || clean.contains("music") || clean.contains("drama") ||
            clean.contains("photo") || clean.contains("creative") || clean.contains("media") -> "🎨"

            // Physical Education & Sports
            clean.contains("p.e") || clean.contains("pe") || clean.contains("sport") ||
            clean.contains("gym") || clean.contains("fitness") || clean.contains("dance") -> "👟"

            // English & Literacy
            clean.contains("eng") || clean.contains("lit") || clean.contains("write") -> "📚"

            // Modern & Classical Languages
            clean.contains("french") || clean.contains("spanish") || clean.contains("german") ||
            clean.contains("gaelic") || clean.contains("lang") || clean.contains("ital") -> "🗣️"

            // Design & Technology / Engineering / Woodworking / Graphic Communication
            clean.contains("wood") || clean.contains("design") ||
            clean.contains("manufacture") || clean.contains("graphic") || clean.contains("engineer") -> "🛠️"

            // Digital Technologies, Computing, Business, Enterprise, Home Economics
            clean.contains("comput") || clean.contains("cyber") || clean.contains("digital") ||
            clean.contains("business") || clean.contains("admin") || clean.contains("cook") ||
            clean.contains("food") || clean.contains("tech") || clean.contains("he ") ||
            clean == "he" || clean.contains("home econ") || clean.contains("enterprise") ||
            clean.contains("retail") -> "💻"

            // Additional S1–S3+ subject mappings aligned with lornshill.com
            clean.contains("jewel") || clean.contains("craft") -> "🛠️"
            clean.contains("lab") || clean.contains("health") -> "🔬"
            clean.contains("music") -> "🎵"
            clean.contains("creative") || clean.contains("media") || clean.contains("photo") -> "🎨"

            // Social Subjects (History, Geography, Modern Studies, RME/RMPS, Criminology, Travel & Tourism)
            clean == "rme" || clean.contains("r.m.e") ||
            clean.contains("geog") || clean.contains("hist") || clean.contains("modern") ||
            clean.contains("rmps") || clean.contains("social") || clean.contains("crimin") ||
            clean.contains("relig") || clean.contains("philos") || clean.contains("tourism") -> "🌍"

            // PSE, Pastoral, Guidance & Tutor
            clean.contains("pse") || clean.contains("guidance") || clean.contains("pastoral") ||
            clean.contains("personal") || clean.contains("tutor") || clean.contains("hub") -> "🤝"

            else -> "📖"
        }
    }
}
