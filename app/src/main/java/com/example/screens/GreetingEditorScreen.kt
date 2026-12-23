package com.example.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GreetingTemplate
import com.example.data.model.Language
import com.example.data.model.SavedGreeting
import com.example.services.GreetingAiService
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.muhurthamColors
import com.example.utils.GreetingCardGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GreetingEditorScreen(
    template: GreetingTemplate,
    initialLanguage: Language,
    savedUserName: String,
    onSaveUserName: (String) -> Unit,
    onSaveCreation: (SavedGreeting) -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val muhurtham = MaterialTheme.muhurthamColors
    val coroutineScope = rememberCoroutineScope()
    val aiService = remember { GreetingAiService() }

    var currentLang by remember { mutableStateOf(initialLanguage) }
    var senderName by remember { mutableStateOf(savedUserName) }
    var messageText by remember {
        mutableStateOf(
            if (currentLang == Language.TELUGU) template.defaultMessageTe else template.defaultMessageEn
        )
    }
    var selectedTextColor by remember { mutableLongStateOf(template.defaultTextColor) }
    var fontSizeMultiplier by remember { mutableFloatStateOf(1.0f) }

    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoZoom by remember { mutableFloatStateOf(1.0f) }
    var photoPanX by remember { mutableFloatStateOf(0f) }
    var photoPanY by remember { mutableFloatStateOf(0f) }

    var isGeneratingAi by remember { mutableStateOf(false) }
    var isSavingOrSharing by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val bitmap = withContext(Dispatchers.IO) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            val source = ImageDecoder.createSource(context.contentResolver, uri)
                            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                                decoder.isMutableRequired = true
                                val maxDim = maxOf(info.size.width, info.size.height)
                                if (maxDim > 1600) {
                                    val sample = (maxDim / 1600).coerceAtLeast(1)
                                    decoder.setTargetSampleSize(sample)
                                }
                            }
                        } else {
                            @Suppress("DEPRECATION")
                            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                        }
                    }
                    photoBitmap = bitmap
                    photoZoom = 1.0f
                    photoPanX = 0f
                    photoPanY = 0f
                } catch (e: Exception) {
                    Log.e("GreetingEditor", "Failed to decode selected photo (${e.javaClass.simpleName})")
                    onShowMessage(
                        if (currentLang == Language.TELUGU) {
                            "ఫోటో లోడ్ చేయడం విఫలమైంది / Failed to load photo"
                        } else {
                            "Failed to load selected photo"
                        }
                    )
                }
            }
        }
    }

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(
        template, messageText, senderName, selectedTextColor,
        fontSizeMultiplier, currentLang, photoBitmap, photoZoom, photoPanX, photoPanY
    ) {
        val params = GreetingCardGenerator.GreetingCardParams(
            template = template,
            messageText = messageText,
            senderName = senderName,
            textColor = selectedTextColor,
            fontSizeMultiplier = fontSizeMultiplier,
            language = currentLang,
            photoBitmap = photoBitmap,
            photoZoom = photoZoom,
            photoPanX = photoPanX,
            photoPanY = photoPanY,
            isPremium = false
        )
        try {
            previewBitmap = withContext(Dispatchers.Default) {
                GreetingCardGenerator.createCardBitmap(params)
            }
        } catch (e: Exception) {
            Log.e("GreetingEditor", "Failed to render greeting preview (${e.javaClass.simpleName})")
        }
    }

    val availableColors = listOf(
        Pair("Cream", 0xFFFFF7EC),
        Pair("Gold", 0xFFD4A537),
        Pair("White", 0xFFFFFFFF),
        Pair("Saffron", 0xFFF28C28)
    )

    val readyMessages = if (currentLang == Language.TELUGU) template.readyMessagesTe else template.readyMessagesEn

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("greeting_editor_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = muhurtham.goldSoftBg,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = muhurtham.goldAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (currentLang == Language.TELUGU) template.titleTe else template.titleEn,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (currentLang == Language.TELUGU) "కార్డ్ ఎడిటర్ / Card Editor" else "Card Editor / కార్డ్ ఎడిటర్",
                            fontFamily = RobotoFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (isSavingOrSharing) return@OutlinedButton
                                isSavingOrSharing = true
                                coroutineScope.launch {
                                    try {
                                        val bmp = previewBitmap ?: return@launch
                                        val (galleryUri, savedFile) = withContext(Dispatchers.IO) {
                                            val uri = GreetingCardGenerator.saveToGallery(
                                                context = context,
                                                bitmap = bmp,
                                                title = template.titleEn
                                            )
                                            val file = GreetingCardGenerator.saveBitmapToSavedCreations(context, bmp)
                                            uri to file
                                        }
                                        val now = System.currentTimeMillis()
                                        val saved = SavedGreeting(
                                            id = now.toString(),
                                            filePath = savedFile.absolutePath,
                                            templateTitle = if (currentLang == Language.TELUGU) template.titleTe else template.titleEn,
                                            userName = senderName,
                                            timestamp = now
                                        )
                                        onSaveCreation(saved)
                                        if (galleryUri != null) {
                                            onShowMessage(
                                                if (currentLang == Language.TELUGU) {
                                                    "కార్డు గ్యాలరీలో సేవ్ చేయబడింది!"
                                                } else {
                                                    "Greeting saved to Photos Gallery!"
                                                }
                                            )
                                        } else {
                                            onShowMessage(
                                                if (currentLang == Language.TELUGU) {
                                                    "కార్డు యాప్‌లో సేవ్ చేయబడింది, గ్యాలరీ సేవ్ విఫలమైంది / Saved in app; gallery save failed"
                                                } else {
                                                    "Saved in My Creations; could not save to Gallery"
                                                }
                                            )
                                        }
                                    } catch (e: Exception) {
                                        Log.e("GreetingEditor", "Failed to save greeting card (${e.javaClass.simpleName})")
                                        onShowMessage(
                                            if (currentLang == Language.TELUGU) {
                                                "సేవ్ చేయడం విఫలమైంది / Failed to save greeting card"
                                            } else {
                                                "Failed to save greeting card"
                                            }
                                        )
                                    } finally {
                                        isSavingOrSharing = false
                                    }
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("greeting_save_gallery_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (currentLang == Language.TELUGU) "సేవ్ / Save" else "Save",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = {
                                if (isSavingOrSharing) return@Button
                                isSavingOrSharing = true
                                coroutineScope.launch {
                                    try {
                                        val bmp = previewBitmap ?: return@launch
                                        val isTelugu = currentLang == Language.TELUGU
                                        val savedFile = withContext(Dispatchers.IO) {
                                            GreetingCardGenerator.saveBitmapToSavedCreations(context, bmp)
                                        }
                                        val now = System.currentTimeMillis()
                                        val saved = SavedGreeting(
                                            id = now.toString(),
                                            filePath = savedFile.absolutePath,
                                            templateTitle = if (isTelugu) template.titleTe else template.titleEn,
                                            userName = senderName,
                                            timestamp = now
                                        )
                                        onSaveCreation(saved)
                                        GreetingCardGenerator.shareGreetingFile(
                                            context = context,
                                            file = savedFile,
                                            isTelugu = isTelugu
                                        )
                                    } catch (e: Exception) {
                                        Log.e("GreetingEditor", "Failed to share greeting card (${e.javaClass.simpleName})")
                                        onShowMessage(
                                            GreetingCardGenerator.formatShareError(
                                                error = e,
                                                isTelugu = currentLang == Language.TELUGU
                                            )
                                        )
                                    } finally {
                                        isSavingOrSharing = false
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                                .testTag("greeting_share_btn")
                        ) {
                            if (isSavingOrSharing) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (currentLang == Language.TELUGU) "పంచుకోండి / Share" else "Share Greeting",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Live Preview Card
            Card(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, muhurtham.goldAccent),
                colors = CardDefaults.cardColors(containerColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .testTag("greeting_live_preview_card")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                if (photoBitmap != null) {
                                    photoZoom = (photoZoom * zoom).coerceIn(0.6f, 3.0f)
                                    photoPanX += pan.x * 2.5f
                                    photoPanY += pan.y * 2.5f
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap!!.asImageBitmap(),
                            contentDescription = "Live Greeting Preview",
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CircularProgressIndicator(color = muhurtham.goldAccent)
                    }

                    if (photoBitmap != null) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = if (currentLang == Language.TELUGU) "ఫోటో జూమ్/మూవ్ చేయవచ్చు" else "Drag/Pinch to adjust photo",
                                fontSize = 10.sp,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Language Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (currentLang == Language.TELUGU) "కార్డు భాష" else "Card Language",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = currentLang == Language.TELUGU,
                        onClick = {
                            currentLang = Language.TELUGU
                            messageText = template.defaultMessageTe
                        },
                        label = { Text("తెలుగు") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                    FilterChip(
                        selected = currentLang == Language.ENGLISH,
                        onClick = {
                            currentLang = Language.ENGLISH
                            messageText = template.defaultMessageEn
                        },
                        label = { Text("English") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Sender Name Input
            OutlinedTextField(
                value = senderName,
                onValueChange = {
                    senderName = it
                    onSaveUserName(it)
                },
                label = {
                    Text(
                        if (currentLang == Language.TELUGU) "మీ పేరు / Your Name" else "Your Name (– from Your Name)"
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("greeting_sender_name_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Photo Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (currentLang == Language.TELUGU) "మీ ఫోటో (ఐచ్ఛికం)" else "Your Photo (Optional)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (photoBitmap == null) {
                            Button(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("greeting_add_photo_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (currentLang == Language.TELUGU) "ఫోటో జోడించండి" else "Add Photo",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    photoBitmap = null
                                    photoZoom = 1.0f
                                    photoPanX = 0f
                                    photoPanY = 0f
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Remove photo",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    if (photoBitmap != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (currentLang == Language.TELUGU) "జూమ్:" else "Zoom:",
                                fontSize = 12.sp,
                                modifier = Modifier.width(50.dp)
                            )
                            Slider(
                                value = photoZoom,
                                onValueChange = { photoZoom = it },
                                valueRange = 0.6f..2.5f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (currentLang == Language.TELUGU) "మార్చు" else "Change",
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Message & AI Write
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (currentLang == Language.TELUGU) "సందేశం / Message" else "Card Message",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Button(
                    onClick = {
                        if (isGeneratingAi) return@Button
                        isGeneratingAi = true
                        coroutineScope.launch {
                            try {
                                val generated = aiService.generateGreetingMessage(
                                    template = template,
                                    language = currentLang,
                                    userSenderName = senderName
                                )
                                if (generated.isNotBlank()) {
                                    messageText = generated
                                }
                            } catch (e: Exception) {
                                onShowMessage("AI సందేశం సిద్ధం చేయడంలో ఆలస్యమైంది")
                            } finally {
                                isGeneratingAi = false
                            }
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = muhurtham.goldAccent,
                        contentColor = Color(0xFF1F1400)
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("greeting_ai_write_btn")
                ) {
                    if (isGeneratingAi) {
                        CircularProgressIndicator(
                            color = Color(0xFF1F1400),
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (currentLang == Language.TELUGU) "AI తో రాయండి" else "Write with AI",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (currentLang == Language.TELUGU) "సిద్ధంగా ఉన్న సందేశాలు:" else "Ready Messages:",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(readyMessages.take(5)) { msg ->
                    val isSelected = messageText == msg
                    FilterChip(
                        selected = isSelected,
                        onClick = { messageText = msg },
                        label = {
                            Text(
                                text = if (msg.length > 28) msg.take(28) + "..." else msg,
                                fontSize = 11.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = messageText,
                onValueChange = { messageText = it },
                label = { Text(if (currentLang == Language.TELUGU) "సందేశం టెక్స్ట్" else "Message Text") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("greeting_message_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Text Color & Font Size
            Text(
                text = if (currentLang == Language.TELUGU) "అక్షరాల రంగు & సైజు" else "Text Color & Size",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((label, colorVal) in availableColors) {
                        val isSelected = selectedTextColor == colorVal
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(colorVal))
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { selectedTextColor = colorVal },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = label,
                                    tint = if (colorVal == 0xFFFFF7EC || colorVal == 0xFFFFFFFF) Color.Black else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.width(160.dp)
                ) {
                    Text("A-", fontFamily = RobotoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Slider(
                        value = fontSizeMultiplier,
                        onValueChange = { fontSizeMultiplier = it },
                        valueRange = 0.75f..1.35f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text("A+", fontFamily = RobotoFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
