package com.relo.appie.util

import com.relo.appie.domain.model.SkillCategory
import kotlin.random.Random

/**
 * AI-style Bio Generator for Worker Profiles
 * 
 * Creates unique, impressive, professional bios every time.
 * Uses dynamic sentence structures, varied adjectives, and
 * skill-specific language to make each worker profile stand out.
 */
object WorkerBioGenerator {
    
    // ══════════════════════════════════════════════════════════════
    // DYNAMIC WORD BANKS - These create variety in every bio
    // ══════════════════════════════════════════════════════════════
    
    private val experienceAdjectives = listOf(
        "dedicated", "skilled", "experienced", "professional", "reliable",
        "hardworking", "trusted", "certified", "expert", "seasoned",
        "accomplished", "proficient", "qualified", "specialized", "trained"
    )
    
    private val workQualities = listOf(
        "precision and attention to detail",
        "quality craftsmanship",
        "exceptional work ethic",
        "outstanding reliability",
        "consistent excellence",
        "unmatched dedication",
        "meticulous attention to quality",
        "proven track record of success"
    )
    
    private val trustPhrases = listOf(
        "Trusted by hundreds of satisfied clients",
        "Building trust through quality work",
        "Known for reliability and honesty",
        "Your project is in safe hands",
        "Committed to customer satisfaction",
        "Reputation built on excellence"
    )
    
    private val closingPhrases = listOf(
        "Ready for your next project.",
        "Available for immediate work.",
        "Let's build something great together.",
        "Quality work, guaranteed.",
        "Your satisfaction is my priority.",
        "Call today for a free consultation.",
        "Hire with confidence."
    )
    
    // ══════════════════════════════════════════════════════════════
    // MAIN BIO GENERATION - Creates unique bio every time
    // ══════════════════════════════════════════════════════════════
    
    /**
     * Generate an impressive, unique professional bio
     * 
     * @param skill The worker's primary skill category
     * @param experience Experience string (e.g., "5 years")
     * @param name Optional worker name for personalization
     * @return A unique, impressive bio string
     */
    fun generateBio(
        skill: SkillCategory,
        experience: String,
        name: String = ""
    ): String {
        val years = extractYears(experience)
        val firstName = name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() }
        
        // Choose bio structure randomly for variety
        return when (Random.nextInt(4)) {
            0 -> generateStyleA(skill, years, firstName)
            1 -> generateStyleB(skill, years, firstName)
            2 -> generateStyleC(skill, years, firstName)
            else -> generateStyleD(skill, years, firstName)
        }
    }
    
    // ══════════════════════════════════════════════════════════════
    // BIO STYLE VARIATIONS - 4 different structures for variety
    // ══════════════════════════════════════════════════════════════
    
    /**
     * Style A: Experience-first approach
     * "With X years of experience..."
     */
    private fun generateStyleA(skill: SkillCategory, years: Int, name: String?): String {
        val adj = experienceAdjectives.random()
        val quality = workQualities.random()
        val closing = closingPhrases.random()
        val skillName = skill.displayName().lowercase()
        
        return buildString {
            append("With $years+ years of hands-on experience, ")
            if (name != null) append("$name is a ") else append("I am a ")
            append("$adj $skillName known for $quality. ")
            append(getSkillSpecificPhrase(skill, years))
            append(" $closing")
        }
    }
    
    /**
     * Style B: Skill-focused approach
     * "Professional [skill] specializing in..."
     */
    private fun generateStyleB(skill: SkillCategory, years: Int, name: String?): String {
        val adj = experienceAdjectives.random()
        val trust = trustPhrases.random()
        val skillName = skill.displayName()
        val specialty = getSkillSpecialty(skill)
        
        return buildString {
            if (name != null) append("$name - ") 
            append("$adj $skillName specializing in $specialty. ")
            append("$years years of professional experience delivering ")
            append("${getQualityDescriptor()} results. ")
            append("$trust.")
        }
    }
    
    /**
     * Style C: Achievement-focused approach  
     * "Accomplished [skill] with proven track record..."
     */
    private fun generateStyleC(skill: SkillCategory, years: Int, name: String?): String {
        val quality = workQualities.random()
        val skillName = skill.displayName().lowercase()
        val projects = getProjectCount(years)
        
        return buildString {
            if (name != null) append("$name: ")
            append("Accomplished $skillName with $years+ years of $quality. ")
            append("Successfully completed ${projects}+ projects. ")
            append(getSkillAchievement(skill))
            append(" ${closingPhrases.random()}")
        }
    }
    
    /**
     * Style D: Personal touch approach
     * "Passionate about [work]..."
     */
    private fun generateStyleD(skill: SkillCategory, years: Int, name: String?): String {
        val passion = getSkillPassion(skill)
        val specialty = getSkillSpecialty(skill)
        
        return buildString {
            if (name != null) append("Hi, I'm $name! ")
            append("Passionate about $passion with $years years of professional experience. ")
            append("Specializing in $specialty with a focus on customer satisfaction. ")
            append(trustPhrases.random())
            append(". ${closingPhrases.random()}")
        }
    }
    
    // ══════════════════════════════════════════════════════════════
    // SKILL-SPECIFIC CONTENT GENERATORS
    // ══════════════════════════════════════════════════════════════
    
    private fun getSkillAction(skill: SkillCategory): String = when (skill) {
        SkillCategory.MASON -> "building strong, lasting structures"
        SkillCategory.CARPENTER -> "crafting beautiful woodwork"
        SkillCategory.ELECTRICIAN -> "ensuring safe electrical systems"
        SkillCategory.PLUMBER -> "solving plumbing challenges"
        SkillCategory.PAINTER -> "transforming spaces with color"
        SkillCategory.HELPER -> "supporting all construction needs"
        SkillCategory.DRIVER -> "providing reliable transportation"
        SkillCategory.LOADER -> "handling goods with care"
        else -> "delivering quality work"
    }
    
    private fun getSkillSpecialty(skill: SkillCategory): String = when (skill) {
        SkillCategory.MASON -> listOf(
            "brick and stone masonry", "residential construction",
            "commercial building projects", "structural repairs",
            "foundation work and concrete finishing"
        ).random()
        SkillCategory.CARPENTER -> listOf(
            "custom furniture and cabinetry", "door and window fitting",
            "wooden flooring installation", "renovation projects",
            "modular furniture assembly"
        ).random()
        SkillCategory.ELECTRICIAN -> listOf(
            "residential wiring", "commercial electrical systems",
            "safety inspections and repairs", "new installations",
            "electrical troubleshooting"
        ).random()
        SkillCategory.PLUMBER -> listOf(
            "pipe installation and repair", "bathroom and kitchen plumbing",
            "water heater services", "drainage solutions",
            "emergency leak repairs"
        ).random()
        SkillCategory.PAINTER -> listOf(
            "interior and exterior painting", "texture and finish work",
            "residential makeovers", "commercial painting projects",
            "decorative painting techniques"
        ).random()
        SkillCategory.HELPER -> listOf(
            "construction assistance", "material handling",
            "site cleanup and preparation", "general labor support",
            "multi-skilled daily work"
        ).random()
        SkillCategory.DRIVER -> listOf(
            "local and long-distance driving", "goods transportation",
            "personal driver services", "delivery operations",
            "safe and timely transport"
        ).random()
        SkillCategory.LOADER -> listOf(
            "warehouse loading/unloading", "moving services",
            "cargo handling", "furniture moving",
            "heavy lifting operations"
        ).random()
        else -> "professional services"
    }
    
    private fun getSkillSpecificPhrase(skill: SkillCategory, years: Int): String = when (skill) {
        SkillCategory.MASON -> "Expert in brick, stone, and concrete work with ${getProjectCount(years)}+ completed projects."
        SkillCategory.CARPENTER -> "Skilled in custom woodwork, furniture making, and precision carpentry."
        SkillCategory.ELECTRICIAN -> "Licensed for all residential and commercial electrical work. Safety first, always."
        SkillCategory.PLUMBER -> "Fast, reliable plumbing solutions for homes and businesses."
        SkillCategory.PAINTER -> "Transforming spaces with clean lines and flawless finishes."
        SkillCategory.HELPER -> "Strong, reliable, and ready to assist on any project."
        SkillCategory.DRIVER -> "Safe driving record with ${years * 10}k+ kilometers covered."
        SkillCategory.LOADER -> "Careful handling of all goods with zero damage record."
        else -> "Professional service you can count on."
    }
    
    private fun getSkillAchievement(skill: SkillCategory): String = when (skill) {
        SkillCategory.MASON -> "Built structures that stand the test of time."
        SkillCategory.CARPENTER -> "Created furniture and fixtures that customers love."
        SkillCategory.ELECTRICIAN -> "Zero safety incidents throughout career."
        SkillCategory.PLUMBER -> "Solved the toughest plumbing problems efficiently."
        SkillCategory.PAINTER -> "Transformed hundreds of homes and offices."
        SkillCategory.HELPER -> "Supported major construction projects successfully."
        SkillCategory.DRIVER -> "Perfect on-time delivery record."
        SkillCategory.LOADER -> "Handled valuable cargo with utmost care."
        else -> "Consistently exceeded client expectations."
    }
    
    private fun getSkillPassion(skill: SkillCategory): String = when (skill) {
        SkillCategory.MASON -> "building strong foundations and beautiful structures"
        SkillCategory.CARPENTER -> "creating functional art from wood"
        SkillCategory.ELECTRICIAN -> "keeping homes and businesses safely powered"
        SkillCategory.PLUMBER -> "ensuring clean water and proper drainage"
        SkillCategory.PAINTER -> "bringing color and life to spaces"
        SkillCategory.HELPER -> "being the reliable support every project needs"
        SkillCategory.DRIVER -> "safe, comfortable transportation"
        SkillCategory.LOADER -> "efficient, careful cargo handling"
        else -> "delivering exceptional service"
    }
    
    private fun getQualityDescriptor(): String = listOf(
        "exceptional", "outstanding", "premium", "top-quality",
        "superior", "first-class", "excellent", "remarkable"
    ).random()
    
    // ══════════════════════════════════════════════════════════════
    // UTILITY FUNCTIONS
    // ══════════════════════════════════════════════════════════════
    
    private fun extractYears(experience: String): Int {
        val numbers = experience.filter { it.isDigit() }
        return numbers.toIntOrNull() ?: 1
    }
    
    private fun getProjectCount(years: Int): Int {
        // Estimate projects based on experience
        return when {
            years >= 10 -> 200 + Random.nextInt(100)
            years >= 5 -> 50 + Random.nextInt(100)
            years >= 2 -> 20 + Random.nextInt(30)
            else -> 10 + Random.nextInt(10)
        }
    }
}
