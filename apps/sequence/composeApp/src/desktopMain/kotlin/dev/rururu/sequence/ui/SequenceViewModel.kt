package dev.rururu.sequence.ui

import androidx.lifecycle.ViewModel
import dev.rururu.sequence.ai.OllamaService
import dev.rururu.sequence.git.GitService
import katana.Inject
import katana.KatanaViewModel

@KatanaViewModel
@Inject
class SequenceViewModel(val gitService: GitService, val ollamaService: OllamaService) : ViewModel()
