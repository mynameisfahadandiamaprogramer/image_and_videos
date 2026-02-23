
package com.example.image_and_videos

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import coil.compose.rememberAsyncImagePainter
import coil.decode.VideoFrameDecoder
import com.example.image_and_videos.ui.theme.Image_and_videosTheme

/* -------------------- VIEWMODEL -------------------- */
class MediaViewModel : ViewModel() {
    var mediaList by mutableStateOf<List<Uri>>(emptyList())
        private set

    var selectedItems by mutableStateOf<Set<Uri>>(emptySet())
        private set

    fun addMedia(uris: List<Uri>) {
        mediaList = mediaList + uris
    }

    fun toggleSelection(uri: Uri) {
        selectedItems = if (selectedItems.contains(uri)) selectedItems - uri
        else selectedItems + uri
    }

    fun deleteSelected() {
        mediaList = mediaList.filterNot { it in selectedItems }
        selectedItems = emptySet()
    }
}

/* -------------------- HELPERS -------------------- */
fun isVideoUri(context: Context, uri: Uri): Boolean {
    val type = context.contentResolver.getType(uri)
    return type?.startsWith("video") == true
}

/* -------------------- MAIN ACTIVITY -------------------- */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Image_and_videosTheme {
                MediaGridScreen()
            }
        }
    }
}

/* -------------------- MAIN SCREEN -------------------- */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaGridScreen(viewModel: MediaViewModel = viewModel()) {
    val context = LocalContext.current
    var fullscreenUri by remember { mutableStateOf<Uri?>(null) }
    var permissionGranted by remember { mutableStateOf(false) }

    // Determine which permissions to request based on Android version
    val permissions = if (Build.VERSION.SDK_INT >= 33)
        arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )
    else
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    // Launcher for requesting permissions
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        permissionGranted = result.all { it.value }
    }

    // Launchers for picking media
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris -> if (permissionGranted) viewModel.addMedia(uris) }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris -> if (permissionGranted) viewModel.addMedia(uris) }

    Scaffold(
        topBar = {
            if (viewModel.selectedItems.isNotEmpty()) {
                TopAppBar(
                    title = { Text("${viewModel.selectedItems.size} selected") },
                    actions = {
                        IconButton(onClick = { viewModel.deleteSelected() }) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete")
                        }
                    }
                )
            }
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .padding(padding)
                .padding(8.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                // Add Images
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (permissionGranted) imagePicker.launch("image/*")
                        else permissionLauncher.launch(permissions)
                    }
                ) { Text("Add Images") }

                // Add Videos
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (permissionGranted) videoPicker.launch("video/*")
                        else permissionLauncher.launch(permissions)
                    }
                ) { Text("Add Videos") }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(viewModel.mediaList) { uri ->
                    MediaItem(
                        uri = uri,
                        selected = uri in viewModel.selectedItems,
                        onClick = { fullscreenUri = uri },
                        onLongPress = { viewModel.toggleSelection(uri) }
                    )
                }
            }
        }
    }
    fullscreenUri?.let {
        FullscreenViewer(uri = it) {
            fullscreenUri = null
        }
    }
}

/* -------------------- GRID ITEM -------------------- */
@Composable
fun MediaItem(
    uri: Uri,
    selected: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current
    val isVideo = remember(uri) { isVideoUri(context, uri) }

    val imageLoader = remember {
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .build()
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .border(
                width = if (selected) 3.dp else 0.dp,
                color = if (selected) Color.Blue else Color.Transparent
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress
            )
    ) {

        Image(
            painter = rememberAsyncImagePainter(model = uri, imageLoader = imageLoader),
            contentDescription = null,
            modifier = Modifier.fillMaxSize()
        )

        if (isVideo) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Video",
                tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(32.dp)
            )
        }
    }
}

/* -------------------- FULLSCREEN VIEWER -------------------- */
@Composable
fun FullscreenViewer(uri: Uri, onClose: () -> Unit) {
    val context = LocalContext.current
    val isVideo = remember(uri) { isVideoUri(context, uri) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable { onClose() }
    ) {
        if (isVideo) {
            AndroidView(
                factory = {
                    VideoView(it).apply {
                        setVideoURI(uri)
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            start()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = rememberAsyncImagePainter(uri),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

