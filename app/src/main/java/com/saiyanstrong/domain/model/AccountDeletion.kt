package com.saiyanstrong.domain.model

/** How deleting the account ended. */
enum class AccountDeletion {
    DELETED,

    /** The server refused: Paddle would go on taking money. */
    SUBSCRIPTION_RUNNING,

    /** No internet, a server error or no answer: not known what the server did. Trying again is safe. */
    FAILED;

    companion object {
        /** The answer of the server function `delete-account`. 410 = the account was gone already; 404 = no such function. */
        fun ofStatus(httpStatus: Int): AccountDeletion = when (httpStatus) {
            in 200..299, 410 -> DELETED
            409 -> SUBSCRIPTION_RUNNING
            else -> FAILED
        }
    }
}
