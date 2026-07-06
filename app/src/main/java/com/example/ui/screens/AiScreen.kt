package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.viewmodel.StudyViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AiScreen(
    viewModel: StudyViewModel,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    // Chat data from ViewModel
    val messages by viewModel.chatMessages.collectAsState()
    val isAiLoading by viewModel.isAiLoading.collectAsState()

    // Study database details
    val activeTopics by viewModel.topics.collectAsState()
    val activeChapters by viewModel.chapters.collectAsState()
    val activeSubjects by viewModel.subjects.collectAsState()

    var textInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val allCommands = remember {
        listOf(
            AutocompleteCommand(
                trigger = "@backlog-toggle",
                description = "Toggle backlog status on or off. Needs 'on' or 'off' at the end. Format: @backlog-toggle Book Chapter Topic on/off",
                category = "Task Actions",
                sampleText = "@backlog-toggle "
            ),
            AutocompleteCommand(
                trigger = "@master-toggle",
                description = "Toggle completed status on or off. Needs 'on' or 'off' at the end. Format: @master-toggle Book Chapter Topic on/off",
                category = "Task Actions",
                sampleText = "@master-toggle "
            ),
            AutocompleteCommand(
                trigger = "@backlog",
                description = "Add status instructions to backlogs. Format: @backlog Book. Chapter. Topic (e.g. '@backlog Physics 11th. Thermodynamics. Entropy')",
                category = "Task Actions",
                sampleText = "@backlog "
            ),
            AutocompleteCommand(
                trigger = "@complete",
                description = "Mark items as completed. Format: @complete Book. Chapter. Topic (e.g. '@complete Physics 11th. Thermodynamics. Entropy')",
                category = "Task Actions",
                sampleText = "@complete "
            ),
            AutocompleteCommand(
                trigger = "@show backlog",
                description = "List all current backlog (wrong or incomplete) units in the chat workspace",
                category = "Task Actions",
                sampleText = "@show backlog"
            ),
            AutocompleteCommand(
                trigger = "@enable done checkbox",
                description = "Show the completed checkbox globally, or for a book/chapter/topic (e.g., '@enable done checkbox for Physics')",
                category = "Feature Controls",
                sampleText = "@enable done checkbox"
            ),
            AutocompleteCommand(
                trigger = "@disable done checkbox",
                description = "Hide the completed checkbox globally, or for a book/chapter/topic (e.g., '@disable done checkbox for Physics')",
                category = "Feature Controls",
                sampleText = "@disable done checkbox"
            ),
            AutocompleteCommand(
                trigger = "@enable backlog toggle",
                description = "Show the backlog status/difficult toggles globally or for specific item (e.g., '@enable backlog toggle for thermo')",
                category = "Feature Controls",
                sampleText = "@enable backlog toggle"
            ),
            AutocompleteCommand(
                trigger = "@disable backlog toggle",
                description = "Hide the backlog status/difficult toggles globally or for specific item (e.g., '@disable backlog toggle for thermo')",
                category = "Feature Controls",
                sampleText = "@disable backlog toggle"
            ),
            AutocompleteCommand(
                trigger = "@enable delete button",
                description = "Show the delete subject/chapter/topic action buttons globally or for specific item (e.g., '@enable delete button')",
                category = "Feature Controls",
                sampleText = "@enable delete button"
            ),
            AutocompleteCommand(
                trigger = "@disable delete button",
                description = "Hide the delete subject/chapter/topic action buttons globally or for specific item (e.g., '@disable delete button')",
                category = "Feature Controls",
                sampleText = "@disable delete button"
            ),
            AutocompleteCommand(
                trigger = "@enable revision section",
                description = "Show revision tracking statistics and revision tracking buttons globally or for specific item (e.g., '@enable revision section')",
                category = "Feature Controls",
                sampleText = "@enable revision section"
            ),
            AutocompleteCommand(
                trigger = "@disable revision section",
                description = "Hide revision tracking statistics and revision tracking buttons globally or for specific item (e.g., '@disable revision section')",
                category = "Feature Controls",
                sampleText = "@disable revision section"
            ),
            AutocompleteCommand(
                trigger = "@enable custom background",
                description = "Display the dynamic stars parallax animated background inside the workspace globally",
                category = "Aesthetics",
                sampleText = "@enable custom background"
            ),
            AutocompleteCommand(
                trigger = "@disable custom background",
                description = "Hide the dynamic stars parallax animated background and fallback to solid slate theme globally",
                category = "Aesthetics",
                sampleText = "@disable custom background"
            ),
            AutocompleteCommand(
                trigger = "@enable add subject",
                description = "Show dynamic 'Add Subject/Book' header action button globally or for specific item (e.g., '@enable add subject')",
                category = "Feature Controls",
                sampleText = "@enable add subject"
            ),
            AutocompleteCommand(
                trigger = "@disable add subject",
                description = "Hide dynamic 'Add Subject/Book' header action button globally or for specific item (e.g., '@disable add subject')",
                category = "Feature Controls",
                sampleText = "@disable add subject"
            ),
            AutocompleteCommand(
                trigger = "@enable add chapter",
                description = "Show 'Add Chapter' syllabus entry trigger globally or for specific item (e.g., '@enable add chapter')",
                category = "Feature Controls",
                sampleText = "@enable add chapter"
            ),
            AutocompleteCommand(
                trigger = "@disable add chapter",
                description = "Hide 'Add Chapter' syllabus entry trigger globally or for specific item (e.g., '@disable add chapter')",
                category = "Feature Controls",
                sampleText = "@disable add chapter"
            ),
            AutocompleteCommand(
                trigger = "@enable add topic",
                description = "Show 'Add Topic' nested subtask trigger globally or for specific item (e.g., '@enable add topic')",
                category = "Feature Controls",
                sampleText = "@enable add topic"
            ),
            AutocompleteCommand(
                trigger = "@disable add topic",
                description = "Hide 'Add Topic' nested subtask trigger globally or for specific item (e.g., '@disable add topic')",
                category = "Feature Controls",
                sampleText = "@disable add topic"
            ),
            AutocompleteCommand(
                trigger = "@enable import button",
                description = "Show the dynamic 'Import JSON Syllabus Template' setup action button globally or for specific item",
                category = "Feature Controls",
                sampleText = "@enable import button"
            ),
            AutocompleteCommand(
                trigger = "@disable import button",
                description = "Hide the dynamic 'Import JSON Syllabus Template' setup action button globally or for specific item",
                category = "Feature Controls",
                sampleText = "@disable import button"
            ),
            AutocompleteCommand(
                trigger = "@enable home tab",
                description = "Show and display the primary 'Home Screen' navigation tab globally or for specific item",
                category = "Navigation Toggles",
                sampleText = "@enable home tab"
            ),
            AutocompleteCommand(
                trigger = "@disable home tab",
                description = "Hide and disable the primary 'Home Screen' navigation tab globally or for specific item",
                category = "Navigation Toggles",
                sampleText = "@disable home tab"
            ),
            AutocompleteCommand(
                trigger = "@enable syllabus tab",
                description = "Show and display the nested 'Syllabus Screen' navigation tab globally or for specific item",
                category = "Navigation Toggles",
                sampleText = "@enable syllabus tab"
            ),
            AutocompleteCommand(
                trigger = "@disable syllabus tab",
                description = "Hide and disable the nested 'Syllabus Screen' navigation tab globally or for specific item",
                category = "Navigation Toggles",
                sampleText = "@disable syllabus tab"
            ),
            AutocompleteCommand(
                trigger = "@enable preset tab",
                description = "Show and display the dynamic 'Presetscatalog Screen' navigation tab globally or for specific item",
                category = "Navigation Toggles",
                sampleText = "@enable preset tab"
            ),
            AutocompleteCommand(
                trigger = "@disable preset tab",
                description = "Hide and disable the dynamic 'Presetscatalog Screen' navigation tab globally or for specific item",
                category = "Navigation Toggles",
                sampleText = "@disable preset tab"
            ),
            AutocompleteCommand(
                trigger = "@enable profile screen",
                description = "Show and display the 'Profile screen' navigation tab globally or for specific item",
                category = "Navigation Toggles",
                sampleText = "@enable profile screen"
            ),
            AutocompleteCommand(
                trigger = "@disable profile screen",
                description = "Hide and disable the 'Profile screen' navigation tab globally or for specific item",
                category = "Navigation Toggles",
                sampleText = "@disable profile screen"
            ),
            AutocompleteCommand(
                trigger = "@toggle",
                description = "Toggle any button/feature in the app on or off. Needs 'on' or 'off' at the end. Format: @toggle [button_name] [hierarchy...] on/off (e.g. '@toggle delete button Physics on')",
                category = "Feature Controls",
                sampleText = "@toggle "
            ),
            AutocompleteCommand(
                trigger = "@add",
                description = "Ingest a new syllabus item. Format: @add Book. Chapter. Topic or @add Book. Chapter or @add Book",
                category = "Creation Toolkit",
                sampleText = "@add "
            )
        )
    }

    val showAutocomplete = textInput.contains("@")
    val filteredCommands = remember(textInput, allCommands, activeSubjects, activeChapters, activeTopics) {
        if (showAutocomplete) {
            val trimInput = textInput.trim()
            val lowerInput = trimInput.lowercase()
            
            var matchedPrefix: String? = null
            if (lowerInput.startsWith("@backlog-toggle")) {
                matchedPrefix = "@backlog-toggle"
            } else if (lowerInput.startsWith("@master-toggle")) {
                matchedPrefix = "@master-toggle"
            } else if (lowerInput.startsWith("@toggle")) {
                val contentAfterToggle = lowerInput.removePrefix("@toggle").trimStart()
                val knownPhrases = listOf(
                    "delete button", "delete allowance", "delete subject", "delete chapter", "delete topic", "deleting", "delete",
                    "revision section", "revision tracker", "revision tracking", "revision button", "revision count", "revisions", "revision panels", "showrevisionsection", "showrevisionbuttons", "revision",
                    "done checkbox", "complete checkbox", "checkbox", "done check", "completed checkbox", "showtopicdonecheckbox",
                    "backlog toggle", "status toggle", "backlog button", "backlog", "difficult", "showtopicstatustoggle",
                    "add subject", "add book", "create subject", "create book", "showaddsubjectbutton",
                    "add chapter", "create chapter", "showaddchapterbutton",
                    "add topic", "add task", "create topic", "create task", "showaddtopicbutton",
                    "import button", "import syllabus", "showimportsyllabusbutton",
                    "home tab", "home screen", "nav home", "shownavhome", "home",
                    "syllabus tab", "syllabus screen", "nav syllabus", "shownavsyllabus", "syllabus",
                    "preset tab", "presets", "nav presets", "shownavpresets", "preset",
                    "profile screen", "profile tab", "nav profile", "analytics", "shownavprofile", "profile",
                    "all tasks", "all task button", "showalltasksbutton",
                    "custom background", "background", "showcustombackground"
                )
                var matchedPhrase: String? = null
                for (phrase in knownPhrases) {
                    if (contentAfterToggle.startsWith(phrase)) {
                        matchedPhrase = phrase
                        break
                    }
                }
                if (matchedPhrase != null) {
                    val exactInput = trimInput.substring(0, "@toggle".length + 1 + matchedPhrase.length)
                    matchedPrefix = exactInput
                } else {
                    matchedPrefix = "@toggle"
                }
            } else if (lowerInput.startsWith("@backlog")) {
                matchedPrefix = "@backlog"
            } else if (lowerInput.startsWith("@complete")) {
                matchedPrefix = "@complete"
            } else if (lowerInput.startsWith("@add")) {
                matchedPrefix = "@add"
            } else if (lowerInput.startsWith("@create")) {
                matchedPrefix = "@create"
            }
            
            if (matchedPrefix != null) {
                val remainder = textInput.substring(matchedPrefix.length).trimStart()
                val lowerRemainder = remainder.lowercase()
                val hasOn = lowerRemainder.endsWith(" on")
                val hasOff = lowerRemainder.endsWith(" off")
                val cleanedRemainder = when {
                    hasOn -> remainder.substring(0, remainder.length - 3).trim()
                    hasOff -> remainder.substring(0, remainder.length - 4).trim()
                    else -> remainder
                }
                
                val sortedSubjects = activeSubjects.sortedByDescending { it.name.length }
                var matchedSubj: Subject? = null
                for (subj in sortedSubjects) {
                    val nameWithSpace = subj.name + " "
                    if (cleanedRemainder.equals(subj.name, ignoreCase = true) || cleanedRemainder.startsWith(nameWithSpace, ignoreCase = true)) {
                        matchedSubj = subj
                        break
                    }
                }
                
                if (matchedSubj == null) {
                    // 1. Suggest Book/Subject Names
                    val typedBookPart = cleanedRemainder
                    val matchedBooks = if (typedBookPart.isEmpty()) {
                        activeSubjects
                    } else {
                        activeSubjects.filter { it.name.contains(typedBookPart, ignoreCase = true) }
                    }
                    
                    matchedBooks.map { subj ->
                        AutocompleteCommand(
                            trigger = "$matchedPrefix ${subj.name}",
                            description = "Suggest Book '${subj.name}'",
                            category = "Books",
                            sampleText = "$matchedPrefix ${subj.name} "
                        )
                    }
                } else {
                    // Match Chapter of this book helper
                    val remainderAfterBook = if (cleanedRemainder.length > matchedSubj.name.length) {
                        cleanedRemainder.substring(matchedSubj.name.length).trimStart()
                    } else {
                        ""
                    }
                    
                    val chaptersOfBook = activeChapters.filter { it.subjectId == matchedSubj.id }
                    val sortedChapters = chaptersOfBook.sortedByDescending { it.name.length }
                    var matchedChap: Chapter? = null
                    for (chap in sortedChapters) {
                        val nameWithSpace = chap.name + " "
                        if (remainderAfterBook.equals(chap.name, ignoreCase = true) || remainderAfterBook.startsWith(nameWithSpace, ignoreCase = true)) {
                            matchedChap = chap
                            break
                        }
                    }
                    
                    if (matchedChap == null) {
                        // 2. Suggest Chapter Names for matched Book
                        val typedChapterPart = remainderAfterBook
                        val matchedChaps = if (typedChapterPart.isEmpty()) {
                            chaptersOfBook
                        } else {
                            chaptersOfBook.filter { it.name.contains(typedChapterPart, ignoreCase = true) }
                        }
                        
                        matchedChaps.map { chap ->
                            AutocompleteCommand(
                                trigger = "$matchedPrefix ${matchedSubj.name} ${chap.name}",
                                description = "Suggest Chapter '${chap.name}' in Book '${matchedSubj.name}'",
                                category = "Chapters",
                                sampleText = "$matchedPrefix ${matchedSubj.name} ${chap.name} "
                            )
                        }
                    } else {
                        // 3. Suggest Topic Names for matched Chapter
                        val remainderAfterChapter = if (remainderAfterBook.length > matchedChap.name.length) {
                            remainderAfterBook.substring(matchedChap.name.length).trimStart()
                        } else {
                            ""
                        }
                        
                        val topicsOfChap = activeTopics.filter { it.chapterId == matchedChap.id }
                        val matchedTops = if (remainderAfterChapter.isEmpty()) {
                            topicsOfChap
                        } else {
                            topicsOfChap.filter { it.name.contains(remainderAfterChapter, ignoreCase = true) }
                        }
                        
                        matchedTops.map { topic ->
                            AutocompleteCommand(
                                trigger = "$matchedPrefix ${matchedSubj.name} ${matchedChap.name} ${topic.name}",
                                description = "Suggest Topic '${topic.name}' in '${matchedChap.name}'",
                                category = "Topics",
                                sampleText = "$matchedPrefix ${matchedSubj.name} ${matchedChap.name} ${topic.name} "
                            )
                        }
                    }
                }
            } else {
                val queryAfterLastAt = textInput.substringAfterLast("@").lowercase().trim()
                if (queryAfterLastAt.isEmpty()) {
                    allCommands
                } else {
                    allCommands.filter { 
                        it.trigger.lowercase().contains(queryAfterLastAt) || 
                        it.description.lowercase().contains(queryAfterLastAt) ||
                        it.category.lowercase().contains(queryAfterLastAt)
                    }
                }
            }
        } else {
            emptyList()
        }
    }

    fun selectCommand(command: AutocompleteCommand) {
        val lastAtIndex = textInput.lastIndexOf("@")
        if (lastAtIndex >= 0) {
            textInput = textInput.substring(0, lastAtIndex) + command.sampleText
        } else {
            textInput = command.sampleText
        }
    }

    val isKeyboardVisible = WindowInsets.isImeVisible
    val bottomPadding = if (isKeyboardVisible) 8.dp else 100.dp

    // Build the dynamic syllabus summary context for Gemini
    val syllabusContextString = remember(activeTopics, activeChapters, activeSubjects) {
        val chaptersMap = activeChapters.associateBy { it.id }
        val subjectsMap = activeSubjects.associateBy { it.id }
        activeTopics.joinToString("\n") { t ->
            val ch = chaptersMap[t.chapterId]
            val sub = ch?.let { subjectsMap[it.subjectId] }
            val compLabel = if (t.completed) "TICKED/COMPLETED" else "OPEN/INCOMPLETE"
            "• [ID: ${t.id}] Parent Chapter: \"${ch?.name ?: "N/A"}\" | Parent Subject: \"${sub?.name ?: "N/A"}\" | Task/Subtask Name: \"${t.name}\" | State: $compLabel"
        }
    }

    // Scroll to bottom whenever messages list changes
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            try {
                listState.animateScrollToItem(messages.size - 1)
            } catch (e: Exception) {
                // Ignore scroll synchronization issues gracefully
            }
        }
    }

    fun handleSendMessage(inputStr: String) {
        val trimmedInput = inputStr.trim()
        if (trimmedInput.isEmpty()) return

        viewModel.sendChatMessageToAi(trimmedInput)
        textInput = ""
        focusManager.clearFocus()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .imePadding()
            .testTag("ai_screen_container")
    ) {
        // --- CHAT GLASS HEADLINE ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.35f))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Aegis AI",
                            tint = Color(0xFFA78BFA),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "AEGIS STUDY AI",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.6f),
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "Syllabus Assistant",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                    }
                }

                IconButton(
                    onClick = { viewModel.clearChatHistory() },
                    colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("clear_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteSweep,
                        contentDescription = "Clear Chat history"
                    )
                }
            }
        }

        // --- MESSAGE LOG COLUMN ---
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No messages yet.\nBegin by talking to Aegis AI about your syllabus!",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("chat_messages_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = messages, key = { it.id }) { message ->
                        ChatBubbleItem(
                            message = message,
                            onConfirm = { checkedMap, proposedList ->
                                val actionType = message.pendingAction?.actionType ?: "CONFIRM_COMPLETE"
                                if (actionType == "WORKFLOW_CONFIRM_CREATE_CHAPTER") {
                                    val subjectId = message.pendingAction?.topicId
                                    val chapterName = message.pendingAction?.topicName
                                    if (subjectId != null && !chapterName.isNullOrBlank()) {
                                        viewModel.createChapterInWorkflow(subjectId, chapterName)
                                    }
                                } else if (actionType == "CONFIRM_CREATE_BOOK") {
                                    val bookName = message.pendingAction?.topicName
                                    if (!bookName.isNullOrBlank()) {
                                        viewModel.createBookInWorkflow(bookName)
                                    }
                                } else if (actionType == "CONFIRM_CREATE_TOPIC") {
                                    val chapterId = message.pendingAction?.topicId
                                    val topicName = message.pendingAction?.topicName
                                    if (chapterId != null && !topicName.isNullOrBlank()) {
                                        viewModel.addTopic(chapterId, topicName)
                                    }
                                } else if (actionType == "CONFIRM_CREATE_CHAPTER") {
                                    val subjectId = message.pendingAction?.topicId
                                    val chapterName = message.pendingAction?.topicName
                                    if (subjectId != null && !chapterName.isNullOrBlank()) {
                                        viewModel.addChapter(subjectId, chapterName)
                                    }
                                } else if (actionType == "SUGGEST_ITEMS") {
                                    proposedList.forEach { p ->
                                        val isChecked = checkedMap[p.id] ?: false
                                        if (isChecked) {
                                            viewModel.importSuggestedItem(p.name)
                                        }
                                    }
                                } else {
                                    proposedList.forEach { p ->
                                        val isArg = checkedMap[p.id] ?: false
                                        if (actionType == "CONFIRM_BACKLOG") {
                                            viewModel.markTopicBacklog(p.id, isArg)
                                        } else {
                                            viewModel.markTopicCompleted(p.id, isArg)
                                        }
                                    }
                                }

                                // Update chat status flags to signify acceptance
                                viewModel.updateChatMessage(message.id) {
                                    it.copy(actionConfirmed = true)
                                }

                                // Append feedback system text
                                val updatedText = when (actionType) {
                                    "CONFIRM_CREATE_BOOK" -> {
                                        "✓ Approved creation of Book '${message.pendingAction?.topicName}'."
                                    }
                                    "WORKFLOW_CONFIRM_CREATE_CHAPTER" -> {
                                        "✓ Approved creation of chapter '${message.pendingAction?.topicName}'."
                                    }
                                    "CONFIRM_CREATE_TOPIC" -> {
                                        "✓ Added task '${message.pendingAction?.topicName}' inside its chapter."
                                    }
                                    "CONFIRM_CREATE_CHAPTER" -> {
                                        "✓ Added chapter '${message.pendingAction?.topicName}' inside its subject."
                                    }
                                    "SUGGEST_ITEMS" -> {
                                        val argNames = proposedList
                                            .filter { checkedMap[it.id] == true }
                                            .map { it.name }
                                        if (argNames.isNotEmpty()) {
                                            "✓ Imported the following suggested items to your study database:\n" + argNames.joinToString("\n") { "• $it" }
                                        } else {
                                            "✓ Declined importing suggestions."
                                        }
                                    }
                                    "CONFIRM_BACKLOG" -> {
                                        val argNames = proposedList
                                            .filter { checkedMap[it.id] == true }
                                            .map { it.name }
                                        if (argNames.isNotEmpty()) {
                                            "✗ Marked the following tasks as wrong / backlog:\n" + argNames.joinToString("\n") { "• $it" }
                                        } else {
                                            "✓ Reset backlog status for selected tasks."
                                        }
                                    }
                                    else -> {
                                        val argNames = proposedList
                                            .filter { checkedMap[it.id] == true }
                                            .map { it.name }
                                        if (argNames.isNotEmpty()) {
                                            "✓ Updated the following tasks as completed:\n" + argNames.joinToString("\n") { "• $it" }
                                        } else {
                                            "✓ Unchecked all selected tasks."
                                        }
                                    }
                                }
                                viewModel.addChatMessage(
                                    ChatMessage(
                                        sender = Sender.SYSTEM,
                                        text = updatedText
                                    )
                                )
                            },
                            onDecline = {
                                val actionType = message.pendingAction?.actionType ?: "CONFIRM_COMPLETE"
                                if (actionType == "WORKFLOW_CONFIRM_CREATE_CHAPTER") {
                                    viewModel.declineWorkflowCreateChapter()
                                }
                                viewModel.updateChatMessage(message.id) {
                                    it.copy(actionConfirmed = false, pendingAction = null)
                                }
                            },
                            topics = activeTopics,
                            chapters = activeChapters,
                            subjects = activeSubjects
                        )
                    }

                    if (isAiLoading) {
                        item {
                            TypingIndicatorBubble()
                        }
                    }
                }
            }
        }

        // --- AUTOCOMPLETE COMMAND SUGGESTIONS POPUP ---
        AnimatedVisibility(
            visible = showAutocomplete && filteredCommands.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF1E1B4B).copy(alpha = 0.95f))
                    .border(1.5.dp, Color(0xFFA78BFA).copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                    .padding(8.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Terminal,
                                contentDescription = null,
                                tint = Color(0xFFA78BFA),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Aegis Commands Toolkit",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFA78BFA),
                                letterSpacing = 0.5.sp
                            )
                        }
                        Text(
                            text = "${filteredCommands.size} option${if (filteredCommands.size == 1) "" else "s"}",
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.4f)
                        )
                    }
                    Divider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(bottom = 4.dp))
                    
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredCommands) { cmd ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectCommand(cmd) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = cmd.trigger,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFFA78BFA).copy(alpha = 0.15f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = cmd.category,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFA78BFA)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = cmd.description,
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.6f)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowRight,
                                    contentDescription = "Select Command",
                                    tint = Color.White.copy(alpha = 0.3f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- GLASS WORKSPACE TEXT INPUT PANEL ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = bottomPadding) // Offset for glassmorphic navigation bar if closed, else snug fit
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    placeholder = {
                        Text(
                            text = "Say e.g. \"I just completed Coulomb's Law\"...",
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.4f)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = Color(0xFFA78BFA)
                    ),
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (textInput.isNotEmpty() && !isAiLoading) {
                                handleSendMessage(textInput)
                            }
                        }
                    ),
                    singleLine = false
                )

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = {
                        if (textInput.isNotEmpty() && !isAiLoading) {
                            handleSendMessage(textInput)
                        }
                    },
                    enabled = textInput.isNotEmpty() && !isAiLoading,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (textInput.isNotEmpty() && !isAiLoading) Color(0xFFA78BFA) else Color.White.copy(alpha = 0.05f),
                        contentColor = if (textInput.isNotEmpty() && !isAiLoading) Color.Black else Color.White.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .testTag("chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Send,
                        contentDescription = "Send text message",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ChatBubbleItem(
    message: ChatMessage,
    onConfirm: (Map<Int, Boolean>, List<ProposedTopicJson>) -> Unit,
    onDecline: () -> Unit,
    topics: List<Topic>,
    chapters: List<Chapter>,
    subjects: List<Subject>
) {
    val bubbleColor = when (message.sender) {
        Sender.USER -> Color(0xFF6D28D9) // Purple
        Sender.AI -> if (message.isError) Color(0xFF7F1D1D) else Color(0xFF1E293B) // Dark slate
        Sender.SYSTEM -> Color(0xFF065F46) // Emerald green
    }

    val bubbleAlignment = when (message.sender) {
        Sender.USER -> Alignment.End
        Sender.AI -> Alignment.Start
        Sender.SYSTEM -> Alignment.CenterHorizontally
    }

    val shape = when (message.sender) {
        Sender.USER -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 2.dp)
        Sender.AI -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp)
        Sender.SYSTEM -> RoundedCornerShape(12.dp)
    }

    val proposedTopics = message.pendingAction?.proposedTopics ?: emptyList()
    val checkedStates = remember(message.id, proposedTopics) {
        mutableStateMapOf<Int, Boolean>().apply {
            proposedTopics.forEach { topic ->
                put(topic.id, topic.preselected)
            }
        }
    }

    // Smooth reveal animation state for chat bubble
    val visibleState = remember(message.id) {
        androidx.compose.animation.core.MutableTransitionState(false).apply {
            targetState = true
        }
    }

    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)) +
                slideInVertically(
                    initialOffsetY = { it / 3 },
                    animationSpec = spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                    )
                ),
        exit = fadeOut(animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = bubbleAlignment
        ) {
            // Label Sender
            if (message.sender != Sender.SYSTEM) {
                Text(
                    text = if (message.sender == Sender.USER) "You" else "Aegis AI",
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.4f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = bubbleColor),
                    shape = shape,
                    modifier = Modifier
                        .widthIn(max = 290.dp)
                        .border(
                            width = 1.dp,
                            color = if (message.isError) Color(0xFFEF4444).copy(alpha = 0.3f) else Color.White.copy(alpha = 0.1f),
                            shape = shape
                        )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = message.text,
                            fontSize = 13.sp,
                            color = Color.White,
                            lineHeight = 18.sp
                        )

                        // Proposals Action confirming options (animated)
                        AnimatedVisibility(
                            visible = message.pendingAction != null && !message.actionConfirmed,
                            enter = expandVertically(animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)) + fadeIn(),
                            exit = shrinkVertically(animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)) + fadeOut()
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(10.dp))
                                Divider(color = Color.White.copy(alpha = 0.15f))
                                Spacer(modifier = Modifier.height(8.dp))

                                if (proposedTopics.isNotEmpty()) {
                                    val actType = message.pendingAction?.actionType
                                    val headerText = if (actType == "CONFIRM_BACKLOG") "Move to Backlog (Wrong/Incomplete):" else "Mark as Completed:"
                                    val headerColor = if (actType == "CONFIRM_BACKLOG") Color(0xFFF87171) else if (actType == "CONFIRM_COMPLETE") Color(0xFF34D399) else Color.White.copy(alpha = 0.7f)
                                    Text(
                                        text = headerText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = headerColor
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))

                                    // Render the checklist of topics
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        proposedTopics.forEach { topic ->
                                            val realTopic = remember(topics, topic.id) { topics.find { it.id == topic.id } }
                                            val parentChapter = remember(chapters, realTopic) { realTopic?.let { t -> chapters.find { it.id == t.chapterId } } }
                                            val parentSubject = remember(subjects, parentChapter) { parentChapter?.let { ch -> subjects.find { it.id == ch.subjectId } } }
                                            val shortLabel = parentSubject?.let { getSubjectShortLabel(it.name, it.code) } ?: ""
                                            val isChecked = checkedStates[topic.id] ?: false
                                            val checkedColor = if (actType == "CONFIRM_BACKLOG") Color(0xFFEF4444) else if (actType == "CONFIRM_COMPLETE") Color(0xFF10B981) else Color(0xFFA78BFA)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        checkedStates[topic.id] = !isChecked
                                                    }
                                                    .padding(vertical = 2.dp)
                                            ) {
                                                Checkbox(
                                                    checked = isChecked,
                                                    onCheckedChange = { checkedVal ->
                                                        checkedStates[topic.id] = checkedVal
                                                    },
                                                    colors = CheckboxDefaults.colors(
                                                        checkedColor = checkedColor,
                                                        uncheckedColor = Color.White.copy(alpha = 0.4f),
                                                        checkmarkColor = Color.Black
                                                    ),
                                                    modifier = Modifier.size(24.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = topic.name,
                                                    fontSize = 12.sp,
                                                    color = if (isChecked) Color.White else Color.White.copy(alpha = 0.6f),
                                                    fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    val actType = message.pendingAction?.actionType
                                    if (actType == "CONFIRM_CREATE_TOPIC" || actType == "CONFIRM_CREATE_CHAPTER") {
                                        Text(
                                            text = "Will be added to your study database:",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White.copy(alpha = 0.7f)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(vertical = 2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = null,
                                                tint = Color(0xFFA78BFA),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = message.pendingAction.topicName ?: "",
                                                fontSize = 12.sp,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = onDecline,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White.copy(alpha = 0.1f),
                                            contentColor = Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(32.dp)
                                            .testTag("cancel_action_button")
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Deny", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }

                                    val actType = message.pendingAction?.actionType
                                    val buttonBaseColor = if (actType == "CONFIRM_BACKLOG") Color(0xFFEF4444) else if (actType == "CONFIRM_COMPLETE") Color(0xFF10B981) else Color(0xFFA78BFA)
                                    val buttonContentColor = if (actType == "CONFIRM_BACKLOG") Color.White else Color.Black

                                    Button(
                                        onClick = { onConfirm(checkedStates.toMap(), proposedTopics) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = buttonBaseColor,
                                            contentColor = buttonContentColor
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .height(32.dp)
                                            .testTag("confirm_action_button")
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Accept", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Action completed status indicator (animated)
                        AnimatedVisibility(
                            visible = message.actionConfirmed,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.White.copy(alpha = 0.15f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = Color(0xFF34D399),
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "Action Completed",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF34D399)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TypingIndicatorBubble() {
    val visibleState = remember {
        androidx.compose.animation.core.MutableTransitionState(false).apply {
            targetState = true
        }
    }

    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)) +
                slideInVertically(
                    initialOffsetY = { it / 3 },
                    animationSpec = spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                    )
                ),
        exit = fadeOut(animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = "Aegis AI",
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.4f),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp),
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.5.dp,
                        color = Color(0xFFA78BFA)
                    )
                    Text(
                        text = "Aegis is identifying tasks...",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.7f),
                        fontFamily = FontFamily.SansSerif
                    )
                }
            }
        }
    }
}

data class AutocompleteCommand(
    val trigger: String,
    val description: String,
    val category: String,
    val sampleText: String
)
