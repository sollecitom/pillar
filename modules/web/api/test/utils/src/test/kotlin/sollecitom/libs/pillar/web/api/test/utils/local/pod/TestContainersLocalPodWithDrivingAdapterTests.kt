package sollecitom.libs.pillar.web.api.test.utils.local.pod

import sollecitom.libs.swissknife.kotlin.failure.policy.suspendCatchingFailures
import assertk.assertThat
import assertk.assertions.isTrue
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import org.testcontainers.containers.GenericContainer
import org.testcontainers.utility.DockerImageName
import sollecitom.libs.swissknife.core.domain.lifecycle.ShutdownFailedException
import sollecitom.libs.swissknife.test.utils.assertions.failedThrowing
import sollecitom.libs.swissknife.web.api.test.utils.local.pod.LocalPodWithWebDrivingAdapter
import sollecitom.libs.swissknife.web.service.domain.WebInterface
import sollecitom.libs.swissknife.web.service.domain.WithWebInterface

@TestInstance(PER_CLASS)
class TestContainersLocalPodWithDrivingAdapterTests {

    @Test
    fun `stopping a pod whose first container fails to stop`() = runTest {

        val failing = ContainerStandIn(image = "failing", failure = IllegalStateException("The container would not stop"))
        val healthy = ContainerStandIn(image = "healthy")
        val pod = LocalPodWithWebDrivingAdapter.testContainers(instances = linkedSetOf(failing, healthy))

        val attempt = suspendCatchingFailures { pod.stop() }

        assertThat(attempt).failedThrowing<ShutdownFailedException>()
        assertThat(healthy.stopped).isTrue()
    }

    // Stands in for a service's container, so stopping it needs no Docker.
    private class ContainerStandIn(image: String, private val failure: Exception? = null) : GenericContainer<ContainerStandIn>(DockerImageName.parse(image)), WithWebInterface {

        var stopped = false

        override val webInterface: WebInterface get() = error("A stand-in serves nothing")

        override fun stop() {

            stopped = true
            failure?.let { throw it }
        }
    }
}
