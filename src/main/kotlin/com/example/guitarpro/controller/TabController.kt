package com.example.guitarpro.controller

import com.example.guitarpro.dto.TabSummary
import com.example.guitarpro.service.TabService
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PageableDefault
import org.springframework.data.web.PagedModel
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.nio.charset.StandardCharsets

@RestController
@RequestMapping("/api/tabs")
class TabController(private val tabs: TabService) {
    @PostMapping("/upload", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun uploadTab(
        @RequestParam("file") file: MultipartFile,
        @RequestParam("title") title: String,
        @RequestParam("artist") artist: String
    ): Map<String, Long> = mapOf("id" to tabs.upload(file.originalFilename, file.bytes, title, artist))

    @GetMapping
    fun getAllTabs(
        @RequestParam("query", required = false) query: String?,
        @PageableDefault(size = 10) pageable: Pageable
    ): PagedModel<TabSummary> = PagedModel(tabs.list(query, pageable))

    @GetMapping("/{id}")
    fun getTab(@PathVariable("id") id: Long): TabSummary = tabs.get(id)

    @GetMapping("/{id}/download")
    fun downloadTab(@PathVariable("id") id: Long): ResponseEntity<ByteArray> {
        val tab = tabs.download(id)
        val disposition = ContentDisposition.attachment()
            .filename(tab.filename, StandardCharsets.UTF_8)
            .build()

        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .body(tab.data)
    }
}
