package dev.rururu.sequence.compose.git

import java.io.File
import katana.Inject
import katana.InstallIn
import katana.Module
import katana.Provides
import katana.Singleton
import katana.SingletonComponent
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.storage.file.FileRepositoryBuilder

interface GitService {
  fun getChangedFiles(): List<String>
}

class JGitService @Inject constructor() : GitService {
  private val repositoryPath: String = System.getProperty("user.dir")

  private val repository: Repository? by lazy {
    try {
      val gitDir = File(repositoryPath, ".git")
      if (gitDir.exists()) {
        FileRepositoryBuilder().setGitDir(gitDir).readEnvironment().findGitDir().build()
      } else {
        null
      }
    } catch (e: Exception) {
      e.printStackTrace()
      null
    }
  }

  override fun getChangedFiles(): List<String> {
    val repo = repository ?: return emptyList()
    return try {
      Git(repo).use { git ->
        val status = git.status().call()
        val changedFiles = mutableSetOf<String>()
        changedFiles.addAll(status.uncommittedChanges)
        changedFiles.addAll(status.untracked)
        changedFiles.addAll(status.added)
        changedFiles.addAll(status.changed)
        changedFiles.addAll(status.modified)
        changedFiles.addAll(status.removed)
        changedFiles.addAll(status.missing)
        changedFiles.addAll(status.conflicting)
        changedFiles.toList().sorted()
      }
    } catch (e: Exception) {
      e.printStackTrace()
      emptyList()
    }
  }
}

@Module
@InstallIn(SingletonComponent::class)
class GitModule {
  @Provides @Singleton fun provideGitService(service: JGitService): GitService = service
}
