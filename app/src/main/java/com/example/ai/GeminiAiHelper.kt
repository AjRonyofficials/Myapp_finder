package com.example.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GeminiAiHelper {

    private val generativeModel by lazy {
        Firebase.ai.generativeModel("gemini-2.5-flash")
    }

    suspend fun summarizeRepository(repoName: String, description: String?, fileList: List<String>): String = withContext(Dispatchers.IO) {
        try {
            val prompt = """
                You are an expert software engineer and code reviewer.
                Analyze the following GitHub repository and provide a concise, structured summary:
                Repository: $repoName
                Description: ${description ?: "No description"}
                Key files/structure sample:
                ${fileList.take(35).joinToString("\n")}

                Please provide:
                1. Overview of what this app/project does.
                2. Architecture & Technologies used (infer from file names/structure).
                3. Key components or modules.
            """.trimIndent()

            val response = generativeModel.generateContent(prompt)
            response.text ?: "Could not generate repository summary."
        } catch (e: Exception) {
            "AI Analysis failed: ${e.localizedMessage}"
        }
    }

    suspend fun explainCode(fileName: String, codeContent: String): String = withContext(Dispatchers.IO) {
        try {
            val truncatedCode = if (codeContent.length > 8000) codeContent.substring(0, 8000) + "\n...[truncated]" else codeContent
            val prompt = """
                You are an expert code reviewer. Please explain the following source code file clearly:
                File Name: $fileName
                Code:
                $truncatedCode

                Provide:
                1. Purpose of this file.
                2. Key functions, classes, or logic.
                3. Potential improvements or notes.
            """.trimIndent()

            val response = generativeModel.generateContent(prompt)
            response.text ?: "Could not explain code."
        } catch (e: Exception) {
            "AI Code Explanation failed: ${e.localizedMessage}"
        }
    }

    suspend fun answerCodeQuestion(codeContext: String, question: String): String = withContext(Dispatchers.IO) {
        try {
            val prompt = """
                You are an expert coding assistant. Based on the following code context, answer the user's question accurately.
                Code Context:
                $codeContext

                User Question: $question
            """.trimIndent()

            val response = generativeModel.generateContent(prompt)
            response.text ?: "No response from AI."
        } catch (e: Exception) {
            "AI QA failed: ${e.localizedMessage}"
        }
    }
}
