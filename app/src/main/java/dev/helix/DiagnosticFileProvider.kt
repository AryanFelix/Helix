package dev.helix

import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import java.io.FileNotFoundException

class DiagnosticFileProvider : FileProvider() {
    private fun validate(uri: Uri) {
        if(uri.lastPathSegment?.matches(Regex("helix-(diagnostic|history|activity)-[0-9]+\\.txt"))!=true)
            throw FileNotFoundException("Technical report unavailable")
    }
    override fun getType(uri: Uri): String {validate(uri);return "text/plain"}
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        validate(uri)
        if(mode!="r")throw FileNotFoundException("Reports are read only")
        return super.openFile(uri,mode)
    }
}
