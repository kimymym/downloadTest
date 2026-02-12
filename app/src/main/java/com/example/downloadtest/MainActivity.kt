package com.example.downloadtest

import android.app.DownloadManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.downloadtest.model.DownloadStatus
import com.example.downloadtest.ui.theme.DownloadTestTheme

class MainActivity : ComponentActivity() {
    private val viewModel:MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DownloadTestTheme {
                val context = LocalContext.current
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Column {
                        Greeting(
                            name = "Android",
                            modifier = Modifier.padding(innerPadding)
                        )

                        Text(
                            text = "Start download",
                            modifier = Modifier
                                .padding(10.dp)
                                .background(Color.Gray)
                                .padding(10.dp)
                                .clickable {
                                    //if (viewModel.hasPermissions(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
                                    viewModel.startDownload(context)
                                }
                        )
                    }

                    val status by viewModel.downloadStatus.collectAsStateWithLifecycle()
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        DownloadProgress(status)
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadProgress(status: DownloadStatus) {
    when (status) {
        DownloadStatus.None -> return
        DownloadStatus.Success -> {
            Text(text = "Download Success",
                modifier = Modifier
                    .wrapContentSize()
                    .padding(10.dp)
                    .background(Color.Black.copy(alpha = 0.5f))
            )
        }
        is DownloadStatus.Failed -> {
            Text(text = "Download Failed\nreason:${status.error}",
                modifier = Modifier
                    .wrapContentSize()
                    .padding(10.dp)
                    .background(Color.Red.copy(alpha = 0.5f))
            )
        }
        is DownloadStatus.Progress -> {
            Text(text = "Download progress:${status.progress}",
                modifier = Modifier
                    .wrapContentSize()
                    .padding(10.dp)
                    .background(Color.Yellow.copy(alpha = 0.5f))
                )
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    DownloadTestTheme {
        Greeting("Android")
    }
}