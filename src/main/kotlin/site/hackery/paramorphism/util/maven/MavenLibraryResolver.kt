package site.hackery.paramorphism.util.maven

import org.apache.maven.repository.internal.MavenRepositorySystemUtils
import org.eclipse.aether.DefaultRepositorySystemSession
import org.eclipse.aether.RepositorySystem
import org.eclipse.aether.artifact.DefaultArtifact
import org.eclipse.aether.connector.basic.BasicRepositoryConnectorFactory
import org.eclipse.aether.impl.DefaultServiceLocator
import org.eclipse.aether.repository.LocalRepository
import org.eclipse.aether.resolution.ArtifactRequest
import org.eclipse.aether.spi.connector.RepositoryConnectorFactory
import org.eclipse.aether.spi.connector.transport.TransporterFactory
import org.eclipse.aether.transport.file.FileTransporterFactory
import site.hackery.paramorphism.util.logging.LogLevel
import site.hackery.paramorphism.util.logging.Logger
import java.io.File

class MavenLibraryResolver(repositoryDir: File) {
    private val localRepository = LocalRepository(repositoryDir)
    private val repositorySystem: RepositorySystem
    private val session: DefaultRepositorySystemSession = MavenRepositorySystemUtils.newSession()

    init {
        @Suppress("DEPRECATION")
        val locator: DefaultServiceLocator = MavenRepositorySystemUtils.newServiceLocator()
        locator.addService(RepositoryConnectorFactory::class.java, BasicRepositoryConnectorFactory::class.java)
        locator.addService(TransporterFactory::class.java, FileTransporterFactory::class.java)
        locator.setErrorHandler(object : DefaultServiceLocator.ErrorHandler() {
            override fun serviceCreationFailed(type: Class<*>?, impl: Class<*>?, exception: Throwable?) {
                val message = exception?.message ?: "An exception occurred while locating a maven library."
                Logger.log(LogLevel.ERROR, message)
            }
        })
        this.repositorySystem = locator.getService(RepositorySystem::class.java)
        this.session.localRepositoryManager = repositorySystem.newLocalRepositoryManager(session, localRepository)
    }

    fun resolveArtifact(coordinates: String): File? {
        val request = ArtifactRequest().apply {
            artifact = DefaultArtifact(coordinates)
        }
        return try {
            repositorySystem.resolveArtifact(session, request).artifact.file
        } catch (ex: Exception) {
            Logger.log(LogLevel.ERROR, "An error occurred while locating a maven library: ${ex.message}")
            null
        }
    }
}
