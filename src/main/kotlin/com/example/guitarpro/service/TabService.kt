package com.example.guitarpro.service

import com.example.guitarpro.dto.TabSummary
import com.example.guitarpro.entity.GuitarTab
import com.example.guitarpro.repository.GuitarTabRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class TabService(private val repository: GuitarTabRepository) {
    data class Download(val filename: String, val data: ByteArray)

    fun upload(filename: String?, data: ByteArray, title: String, artist: String): Long {
        val songTitle = title.trim()
        val songArtist = artist.trim()

        if (data.isEmpty()) throw ServiceException.InvalidUpload("File must not be empty")
        if (songTitle.length !in 1..255 || songArtist.length !in 1..255) {
            throw ServiceException.InvalidUpload("Title and artist must each contain 1 to 255 characters")
        }

        val tab = repository.save(
            GuitarTab(
                filename = filename?.takeIf { it.isNotBlank() } ?: "tab.gp",
                data = data,
                title = songTitle,
                artist = songArtist,
                uploadedAt = LocalDateTime.now()
            )
        )
        return checkNotNull(tab.id)
    }

    fun list(query: String?, pageable: Pageable): Page<TabSummary> {
        val page = PageRequest.of(pageable.pageNumber, pageable.pageSize)
        return repository.findCatalog(query.orEmpty().trim(), page)
    }

    fun get(id: Long): TabSummary = repository.findSummary(id) ?: throw ServiceException.TabNotFound()

    @Transactional(readOnly = true)
    fun download(id: Long): Download {
        val tab = repository.findById(id).orElseThrow { ServiceException.TabNotFound() }
        return Download(tab.filename, tab.data)
    }
}
