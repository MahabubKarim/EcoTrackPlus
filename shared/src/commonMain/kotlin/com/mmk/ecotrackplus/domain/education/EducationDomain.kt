package com.mmk.ecotrackplus.domain.education

import com.mmk.ecotrackplus.domain.model.*
import kotlinx.coroutines.flow.Flow

interface EducationRepository {
    fun observeArticles(): Flow<List<EduArticle>>
    fun observeQuizzes(): Flow<List<Quiz>>
    suspend fun getArticlesByGoal(goal: SdgGoal): List<EduArticle>
    suspend fun getQuiz(id: String): Quiz?
    suspend fun submitQuizResult(userId: String, quizId: String, score: Int): Result<Unit>
}

class GetArticlesUseCase(private val repository: EducationRepository) {
    operator fun invoke(): Flow<List<EduArticle>> = repository.observeArticles()
}

class GetQuizzesUseCase(private val repository: EducationRepository) {
    operator fun invoke(): Flow<List<Quiz>> = repository.observeQuizzes()
}

class GetArticlesByGoalUseCase(private val repository: EducationRepository) {
    suspend operator fun invoke(goal: SdgGoal): List<EduArticle> = repository.getArticlesByGoal(goal)
}

class GetQuizUseCase(private val repository: EducationRepository) {
    suspend operator fun invoke(id: String): Quiz? = repository.getQuiz(id)
}
