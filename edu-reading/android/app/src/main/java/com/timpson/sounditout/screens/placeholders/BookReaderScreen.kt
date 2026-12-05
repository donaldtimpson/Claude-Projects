package com.timpson.sounditout.screens

import androidx.compose.runtime.Composable
import com.timpson.sounditout.core.ReadingContent

// PLACEHOLDER — not ported yet.
// Port of BookReader (+ WrapWords/FlowLayout) (Views/BooksView.swift). Replace this file with the real implementation in
// screens/BookReaderScreen.kt (same package, same signature) and delete this one.
// 
@Composable
fun BookReaderScreen(book: ReadingContent.Book) {
    PlaceholderScreen(
        function = "BookReaderScreen",
        swift = "BookReader (+ WrapWords/FlowLayout)",
        file = "Views/BooksView.swift",
        args = "book: ReadingContent.Book" + "  [" + listOf<Any?>(book).joinToString() + "]",
    )
}
