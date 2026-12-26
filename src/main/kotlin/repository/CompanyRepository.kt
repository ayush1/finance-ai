package com.example.repository

import com.example.model.CompanyExplanation
import com.example.service.ExplanationStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.sql.Timestamp
import javax.sql.DataSource

class PostgresExplanationStore(private val dataSource: DataSource) : ExplanationStore {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun find(symbol: String, promptVersion: String, model: String, notBefore: Long): CompanyExplanation? =
        withContext(Dispatchers.IO) {
            dataSource.connection.use { conn ->
                conn.prepareStatement(
                    "SELECT explanation_json FROM company_explanations " +
                        "WHERE symbol = ? AND prompt_version = ? AND model = ? AND generated_at >= ?"
                ).use { st ->
                    st.setString(1, symbol)
                    st.setString(2, promptVersion)
                    st.setString(3, model)
                    st.setTimestamp(4, Timestamp(notBefore))
                    st.executeQuery().use { rs ->
                        if (rs.next()) json.decodeFromString<CompanyExplanation>(rs.getString(1)) else null
                    }
                }
            }
        }

    override suspend fun findDataHash(symbol: String, promptVersion: String, model: String): String? =
        withContext(Dispatchers.IO) {
            dataSource.connection.use { conn ->
                conn.prepareStatement(
                    "SELECT data_hash FROM company_explanations WHERE symbol = ? AND prompt_version = ? AND model = ?"
                ).use { st ->
                    st.setString(1, symbol)
                    st.setString(2, promptVersion)
                    st.setString(3, model)
                    st.executeQuery().use { rs -> if (rs.next()) rs.getString(1) else null }
                }
            }
        }

    override suspend fun touch(symbol: String, promptVersion: String, model: String) {
        withContext(Dispatchers.IO) {
            dataSource.connection.use { conn ->
                conn.prepareStatement(
                    "UPDATE company_explanations SET generated_at = now() " +
                        "WHERE symbol = ? AND prompt_version = ? AND model = ?"
                ).use { st ->
                    st.setString(1, symbol)
                    st.setString(2, promptVersion)
                    st.setString(3, model)
                    st.executeUpdate()
                }
            }
        }
    }

    override suspend fun save(
        symbol: String, promptVersion: String, model: String, dataHash: String, explanation: CompanyExplanation
    ) = withContext(Dispatchers.IO) {
        dataSource.connection.use { conn ->
            conn.prepareStatement(
                "INSERT INTO company_explanations (symbol, prompt_version, model, data_hash, explanation_json, generated_at) " +
                    "VALUES (?, ?, ?, ?, ?, now()) " +
                    "ON CONFLICT (symbol, prompt_version, model) DO UPDATE SET " +
                    "data_hash = EXCLUDED.data_hash, explanation_json = EXCLUDED.explanation_json, generated_at = now()"
            ).use { st ->
                st.setString(1, symbol)
                st.setString(2, promptVersion)
                st.setString(3, model)
                st.setString(4, dataHash)
                st.setString(5, json.encodeToString(explanation))
                st.executeUpdate()
            }
        }
        Unit
    }
}
