package com.example.guitarpro.service

import com.example.guitarpro.dto.TabSummary
import com.example.guitarpro.entity.GuitarTab
import com.example.guitarpro.repository.AccountRepository
import com.example.guitarpro.repository.GuitarTabRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class TabService(
    private val repository: GuitarTabRepository,
    private val accounts: AccountRepository
) {
    data class Download(val filename: String, val data: ByteArray)

    @Transactional
    fun upload(login: String, filename: String?, data: ByteArray, title: String?, artist: String?): Long {
        val originalName = filename?.substringAfterLast('/')?.substringAfterLast('\\')?.trim()
            ?.takeIf { it.isNotBlank() } ?: "tab.gp"
        val songTitle = title?.trim()?.takeIf { it.isNotEmpty() } ?: originalName
        val songArtist = artist?.trim()?.takeIf { it.isNotEmpty() }

        if (data.isEmpty()) throw ServiceException.InvalidUpload("File must not be empty")
        if (originalName.length > 255 || songTitle.length > 255 || (songArtist?.length ?: 0) > 255) {
            throw ServiceException.InvalidUpload("Filename, title and artist can contain up to 255 characters each")
        }

        val owner = accounts.findByLogin(login) ?: throw ServiceException.AccountRequired()
        val tab = repository.save(
            GuitarTab(
                filename = originalName,
                data = data,
                title = songTitle,
                artist = songArtist,
                uploadedAt = LocalDateTime.now(),
                owner = owner
            )
        )
        return checkNotNull(tab.id)
    }

    fun list(login: String, pageable: Pageable): Page<TabSummary> {
        val page = PageRequest.of(pageable.pageNumber, pageable.pageSize)
        return repository.findAllForOwner(login, page)
    }

    fun get(login: String, id: Long): TabSummary =
        repository.findSummaryForOwner(id, login) ?: throw ServiceException.TabNotFound()

    @Transactional(readOnly = true)
    fun download(login: String, id: Long): Download {
        val tab = repository.findByIdAndOwner_Login(id, login) ?: throw ServiceException.TabNotFound()
        return Download(tab.filename, tab.data)
    }
}
