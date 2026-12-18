package au.iris.local.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class GitHubPullSummary(
    val number: Int,
    val title: String,
    val author: String,
    val updatedAt: String,
)

data class GitHubWorkflowRunSummary(
    val name: String,
    val status: String,
    val conclusion: String,
    val updatedAt: String,
)

data class GitHubRepoStatus(
    val fullName: String,
    val description: String,
    val defaultBranch: String,
    val openIssuesCount: Int,
    val starsCount: Int,
    val openPulls: List<GitHubPullSummary>,
    val recentRuns: List<GitHubWorkflowRunSummary>,
)

/**
 * Pure-Kotlin guardrail: ALWAYS blocks ebenappel/iris-data (case-insensitive)
 * or any repository ending in /iris-data.
 */
fun isBlockedGitHubRepo(repoFullName: String): Boolean {
    val normalised = repoFullName.trim().lowercase(Locale.ROOT)
    if (normalised.isEmpty()) return false
    return normalised == "ebenappel/iris-data" || normalised.endsWith("/iris-data")
}

/**
 * Read-only GitHub REST API monitor for user repositories.
 */
object GitHubMonitorClient {
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val USER_AGENT = "IrisLocalAU/1.0"

    suspend fun fetchRepoStatus(
        owner: String,
        repo: String,
        optionalToken: String? = null,
    ): Result<GitHubRepoStatus> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            require(cleanOwner.isNotEmpty() && cleanRepo.isNotEmpty()) {
                "Please enter both owner and repository name."
            }
            val fullName = "$cleanOwner/$cleanRepo"
            if (isBlockedGitHubRepo(fullName)) {
                throw SecurityException("Access to $fullName is blocked by Iris Local privacy guardrails.")
            }

            val repoJson = JSONObject(
                getJson("https://api.github.com/repos/$cleanOwner/$cleanRepo", optionalToken)
            )
            val pullsJson = JSONArray(
                getJson("https://api.github.com/repos/$cleanOwner/$cleanRepo/pulls?state=open&per_page=5", optionalToken)
            )
            val runsRoot = JSONObject(
                getJson("https://api.github.com/repos/$cleanOwner/$cleanRepo/actions/runs?per_page=5", optionalToken)
            )

            val pulls = ArrayList<GitHubPullSummary>(pullsJson.length())
            for (i in 0 until pullsJson.length()) {
                val p = pullsJson.optJSONObject(i) ?: continue
                pulls.add(
                    GitHubPullSummary(
                        number = p.optInt("number", 0),
                        title = p.optString("title", "Untitled PR"),
                        author = p.optJSONObject("user")?.optString("login", "unknown").orEmpty(),
                        updatedAt = p.optString("updated_at", ""),
                    )
                )
            }

            val runsArr = runsRoot.optJSONArray("workflow_runs") ?: JSONArray()
            val runs = ArrayList<GitHubWorkflowRunSummary>(runsArr.length())
            for (i in 0 until runsArr.length()) {
                val r = runsArr.optJSONObject(i) ?: continue
                runs.add(
                    GitHubWorkflowRunSummary(
                        name = r.optString("name", "Workflow"),
                        status = r.optString("status", "unknown"),
                        conclusion = r.optString("conclusion", "").ifBlank { "in_progress" },
                        updatedAt = r.optString("updated_at", ""),
                    )
                )
            }

            GitHubRepoStatus(
                fullName = repoJson.optString("full_name", fullName),
                description = repoJson.optString("description", ""),
                defaultBranch = repoJson.optString("default_branch", "main"),
                openIssuesCount = repoJson.optInt("open_issues_count", 0),
                starsCount = repoJson.optInt("stargazers_count", 0),
                openPulls = pulls,
                recentRuns = runs,
            )
        }
    }

    private fun getJson(urlString: String, optionalToken: String?): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", USER_AGENT)
            val token = optionalToken?.trim().orEmpty()
            if (token.isNotEmpty()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IllegalStateException("GitHub API HTTP $code${if (errBody.isNotBlank()) ": ${errBody.take(120)}" else ""}")
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
