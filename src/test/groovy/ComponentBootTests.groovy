import spock.lang.*
import org.moqui.context.ExecutionContext
import org.moqui.Moqui
import org.moqui.rules.RuleSets

import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

class ComponentBootTests extends Specification {
    @Shared ExecutionContext ec

    def setupSpec() { ec = Moqui.getExecutionContext(); RulesTestData.ensureLoaded(ec); ec.user.internalLoginUser("john.doe") }
    def cleanupSpec() { if (ec != null) ec.destroy() }

    def "Moqui starts with the moqui-rules component loaded"() {
        expect:
        ec.factory.getComponentBaseLocations().containsKey("moqui-rules")
    }

    def "every seeded decision builds"() {
        when:
        RuleSets ruleSets = ec.getTool("Rules", RuleSets)
        // data loaded after boot is not built yet, so ask for each decision; this builds it if it is not cached
        List builtRuleSets = ["SWITCH_ON_A_JOB", "HAS_DIGITAL_GOOD"].collect { ruleSets.builtRuleSet(it) }
        List<String> builtRuleSetIds = ec.cache.getCache(RuleSets.CACHE_NAME).collect { it.key }

        then:
        ruleSets != null
        builtRuleSets.every { it != null }
        builtRuleSetIds.containsAll(["SWITCH_ON_A_JOB", "HAS_DIGITAL_GOOD"])
    }

    def "the decisions' halt timer ends when Moqui destroys the tool, and the next decision gets a new one"() {
        given:
        RuleSets ruleSets = ec.getTool("Rules", RuleSets)
        ScheduledExecutorService running = ruleSets.haltTimer()

        when: "Moqui stops the tool"
        ec.factory.getToolFactory("Rules").destroy()

        then: "its timer thread ends, so a restart leaves none behind"
        running.isShutdown()
        running.awaitTermination(5, TimeUnit.SECONDS)

        and: "a decision after that is still bounded, by a new timer"
        ScheduledExecutorService next = ruleSets.haltTimer()
        !next.is(running)
        !next.isShutdown()
    }
}
