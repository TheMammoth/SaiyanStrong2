package com.saiyanstrong.domain.util

import java.io.IOException
import java.io.InterruptedIOException
import java.net.ProtocolException
import java.net.SocketException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** The only error whose text is shown: we wrote it. Never put the message of another error in it. */
class OwnMessageException(val text: String) : Exception(text)

/** The phone didn't reach the server. */
class NoInternetException : IOException("No internet")

/** Takes the place of an error of a cloud call: the message of the real one can have the sign-in token in it. */
class CloudException : Exception("Cloud call failed")

const val NO_INTERNET_TEXT = "No internet connection. Check it and try again."

/** Also a connection that broke or took too long. A full disk or an answer like "404" is none. */
fun Throwable.isNoInternet(): Boolean = generateSequence(this) { it.cause }.take(MAX_CAUSES).any {
    it is NoInternetException || it is UnknownHostException || it is SocketException || it is InterruptedIOException ||
        it is SSLException || it is ProtocolException
}

/** What the user reads. [failed] = the text of this action; the message of an unknown error is never used. */
fun Throwable.userText(failed: String): String = when {
    this is OwnMessageException -> text
    isNoInternet() -> NO_INTERNET_TEXT
    else -> failed
}

private const val MAX_CAUSES = 10
