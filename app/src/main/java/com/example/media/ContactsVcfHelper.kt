package com.example.media

import android.content.Context
import android.provider.ContactsContract
import com.example.model.FileCategory
import com.example.model.TransferCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Lee los contactos reales del teléfono mediante ContactsContract y genera un archivo
 * estándar vCard (.vcf) listo para enviar por USB e importar con el sistema en el receptor.
 */
class ContactsVcfHelper(private val context: Context) {

    data class ContactsExportResult(
        val candidate: TransferCandidate?,
        val contactCount: Int,
        val errorMessage: String? = null
    )

    suspend fun exportContactsToVcf(): ContactsExportResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val builder = StringBuilder()
        var exportedCount = 0

        val contactsProjection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY
        )

        val cursor = runCatching {
            resolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                contactsProjection,
                null,
                null,
                "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} ASC"
            )
        }.getOrElse { err ->
            return@withContext ContactsExportResult(
                candidate = null,
                contactCount = 0,
                errorMessage = "No se pudo leer la agenda: ${err.message}"
            )
        } ?: return@withContext ContactsExportResult(
            candidate = null,
            contactCount = 0,
            errorMessage = "La agenda devolvió una consulta vacía."
        )

        cursor.use { c ->
            val idCol = c.getColumnIndex(ContactsContract.Contacts._ID)
            val nameCol = c.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
            while (c.moveToNext()) {
                val contactId = if (idCol >= 0) c.getString(idCol) else continue
                val displayName = (if (nameCol >= 0) c.getString(nameCol) else null)
                    ?.trim()
                    .orEmpty()

                val phones = mutableListOf<String>()
                resolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                    arrayOf(contactId),
                    null
                )?.use { pc ->
                    val numCol = pc.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (pc.moveToNext()) {
                        val number = if (numCol >= 0) pc.getString(numCol)?.trim() else null
                        if (!number.isNullOrEmpty() && number !in phones) {
                            phones.add(number)
                        }
                    }
                }

                val emails = mutableListOf<String>()
                resolver.query(
                    ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS),
                    "${ContactsContract.CommonDataKinds.Email.CONTACT_ID} = ?",
                    arrayOf(contactId),
                    null
                )?.use { ec ->
                    val emailCol = ec.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
                    while (ec.moveToNext()) {
                        val email = if (emailCol >= 0) ec.getString(emailCol)?.trim() else null
                        if (!email.isNullOrEmpty() && email !in emails) {
                            emails.add(email)
                        }
                    }
                }

                if (displayName.isEmpty() && phones.isEmpty() && emails.isEmpty()) continue

                val safeName = displayName.ifEmpty { phones.firstOrNull() ?: "Contacto" }
                builder.appendLine("BEGIN:VCARD")
                builder.appendLine("VERSION:3.0")
                builder.appendLine("FN:${escapeVCard(safeName)}")
                builder.appendLine("N:${escapeVCard(safeName)};;;;")
                phones.forEach { num ->
                    builder.appendLine("TEL;TYPE=CELL:$num")
                }
                emails.forEach { mail ->
                    builder.appendLine("EMAIL;TYPE=INTERNET:$mail")
                }
                builder.appendLine("END:VCARD")
                exportedCount++
            }
        }

        if (exportedCount == 0) {
            return@withContext ContactsExportResult(
                candidate = null,
                contactCount = 0,
                errorMessage = "No hay contactos guardados para exportar."
            )
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val vcfFile = File(exportDir, "Contactos_CableLink_$dateStamp.vcf")
        vcfFile.writeText(builder.toString(), Charsets.UTF_8)

        val candidate = TransferCandidate(
            id = UUID.randomUUID().toString(),
            name = vcfFile.name,
            uriString = vcfFile.absolutePath,
            sizeBytes = vcfFile.length(),
            category = FileCategory.DOCUMENTOS,
            mimeType = "text/x-vcard",
            relativeSubPath = "Contactos",
            selected = true
        )

        ContactsExportResult(candidate = candidate, contactCount = exportedCount)
    }

    private fun escapeVCard(input: String): String =
        input.replace("\\", "\\\\")
            .replace("\n", "\\n")
            .replace(";", "\\;")
            .replace(",", "\\,")
}
