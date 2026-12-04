package com.midey.outreachlab

import com.midey.outreachlab.data.MatchType
import com.midey.outreachlab.data.OutreachTemplate
import com.midey.outreachlab.data.PromptSettings
import com.midey.outreachlab.data.ProviderId
import com.midey.outreachlab.data.RowState
import com.midey.outreachlab.utils.BackupExporter
import com.midey.outreachlab.utils.DefaultPrompts
import com.midey.outreachlab.utils.FullBackupPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class BackupExporterTest {

    @Test
    fun testFullBackupRoundtrip() {
        val payload = FullBackupPayload(
            templates = listOf(
                OutreachTemplate(name = "Test 1", subject = "Sub 1", plainTextBody = "Body 1", htmlBody = "<p>Html 1</p>")
            ),
            activeTemplateId = "t1",
            subject = "Subject Test",
            body = "Body Test",
            html = "<p>Html Test</p>",
            htmlMode = true,
            targetEmailHeader = "email",
            domainHeader = "domain",
            userName = "Midey",
            prompts = DefaultPrompts.defaults(),
            providerConfigs = emptyMap(),
            activeProvider = ProviderId.GEMINI,
            analyticsTimestamps = listOf(1700000000000L),
            lifetimeTierCount = 42,
            sentHistoryEmails = listOf(Triple("a@b.com", "b.com", 1700000000000L)),
            activeCampaignName = "Camp A",
            activeHeaders = listOf("email", "domain"),
            activeRows = listOf(mapOf("email" to "a@b.com", "domain" to "b.com"))
        )

        val out = ByteArrayOutputStream()
        BackupExporter.exportFullBackup(payload, out)
        val restored = BackupExporter.importFullBackup(ByteArrayInputStream(out.toByteArray()))

        assertEquals(1, restored.templates.size)
        assertEquals("email", restored.targetEmailHeader)
        assertEquals("Midey", restored.userName)
        assertEquals(42, restored.lifetimeTierCount)
        assertEquals(1, restored.activeRows.size)
        assertEquals("a@b.com", restored.activeRows[0]["email"])
    }

    @Test
    fun testLovableWebBackupRestore() {
        val webJson = """
            {
              "app": "Midey",
              "version": 1,
              "state": {
                "outreachName": "MideyWeb",
                "activeTemplateId": "tpl-web",
                "subjectA": "Hello {first_name}",
                "bodyA": "Body from Lovable",
                "htmlB": "<p>Hi Web</p>",
                "htmlMode": false,
                "targetEmailHeader": "Email",
                "domainHeader": "Domain",
                "activeProvider": "openrouter",
                "providerModel": {"openrouter": "meta-llama/llama-3.3-70b-instruct:free"},
                "filterMatchMode": "any",
                "filterStrictMode": true,
                "sendCounter": 17,
                "normalSignatures": ["Best, Midey"],
                "rowStates": {"0": "processed", "1": "pending"},
                "filters": [
                  {"id": "f1", "header": "Email", "matchType": "endsWith", "value": "@gmail.com"}
                ],
                "templates": [
                  {"id": "tpl-web", "name": "Web Tpl", "subject": "Hello {first_name}", "plainTextBody": "Body from Lovable", "htmlBody": "<p>Hi Web</p>"}
                ]
              },
              "csvData": {
                "headers": ["Email", "Country", "Domain"],
                "rows": [
                  {"Email": "alice@gmail.com", "Country": "US", "Domain": "gmail.com"},
                  {"Email": "bob@yahoo.com", "Country": "UK", "Domain": "yahoo.com"}
                ]
              },
              "openrouterKeys": [
                {"id": "k1", "label": "Primary", "value": "sk-or-test", "enabled": true, "status": "ACTIVE"}
              ],
              "sendStats": {
                "events": [1700000001000, 1700000002000]
              }
            }
        """.trimIndent()

        val restored = BackupExporter.importFullBackup(ByteArrayInputStream(webJson.toByteArray(Charsets.UTF_8)))

        assertEquals("MideyWeb", restored.userName)
        assertEquals("Hello {first_name}", restored.subject)
        assertEquals("Body from Lovable", restored.body)
        assertEquals(ProviderId.OPENROUTER, restored.activeProvider)
        assertEquals(2, restored.activeRows.size)
        assertEquals("alice@gmail.com", restored.activeRows[0]["Email"])
        assertEquals(RowState.PROCESSED, restored.rowStates[0])
        assertEquals(1, restored.filters.size)
        assertEquals(MatchType.ENDS_WITH, restored.filters[0].matchType)
        assertEquals("@gmail.com", restored.filters[0].value)
        assertTrue(restored.filterStrictMode)
        assertEquals("any", restored.filterMatchMode)
        assertEquals(17, restored.sendCounter)
        assertEquals(2, restored.analyticsTimestamps.size)
        assertEquals(1, restored.providerConfigs[ProviderId.OPENROUTER]?.keys?.size)
    }
}
