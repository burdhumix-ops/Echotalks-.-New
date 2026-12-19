package co.znxdnd.echotalk.data.stories

sealed interface VisibilityStep {
    data object EnableLink : VisibilityStep
    data object DisableLink : VisibilityStep
    data object WriteVisibility : VisibilityStep
}

object VisibilityPlan {
    /**
     * The order matters. A file must never be public while its row hides it, and a row must never hide
     * a file that is still public.
     */
    fun steps(from: StoryVisibility, to: StoryVisibility): List<VisibilityStep> {
        if (from == to) return emptyList()
        val fromLink = StoryRules.needsLink(from)
        val toLink = StoryRules.needsLink(to)
        return when {
            !fromLink && toLink -> listOf(VisibilityStep.EnableLink, VisibilityStep.WriteVisibility)
            fromLink && !toLink -> listOf(VisibilityStep.WriteVisibility, VisibilityStep.DisableLink)
            else -> listOf(VisibilityStep.WriteVisibility)
        }
    }
}
