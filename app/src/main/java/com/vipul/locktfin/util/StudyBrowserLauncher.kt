package com.vipul.locktfin.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.vipul.locktfin.data.BrowserChoice

data class BrowserLaunchResult(
    val launchedBrowserLabel: String,
    val fallbackUsed: Boolean,
    val success: Boolean
)

object StudyBrowserLauncher {

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun openStudyUrl(
        context: Context,
        rawUrl: String,
        preferredChoice: BrowserChoice
    ): BrowserLaunchResult {
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl
        } else {
            "https://$rawUrl"
        }
        val uri = Uri.parse(normalized)

        val preferredPkg = preferredChoice.packageName
        if (preferredPkg != null && canHandleUri(context, uri, preferredPkg)) {
            return launchExplicit(context, uri, preferredPkg, preferredChoice.label, fallbackUsed = false)
        }

        // Default fallback chain: Brave -> Chrome -> System Default Browser
        val fallbackChain = listOf(
            BrowserChoice.BRAVE,
            BrowserChoice.CHROME
        ).filter { it != preferredChoice }

        for (candidate in fallbackChain) {
            val pkg = candidate.packageName ?: continue
            if (canHandleUri(context, uri, pkg)) {
                return launchExplicit(context, uri, pkg, candidate.label, fallbackUsed = true)
            }
        }

        // System browser fallback
        return runCatching {
            val systemIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(systemIntent)
            BrowserLaunchResult(
                launchedBrowserLabel = BrowserChoice.SYSTEM_DEFAULT.label,
                fallbackUsed = preferredPkg != null,
                success = true
            )
        }.getOrElse {
            BrowserLaunchResult(
                launchedBrowserLabel = "None",
                fallbackUsed = true,
                success = false
            )
        }
    }

    private fun canHandleUri(context: Context, uri: Uri, packageName: String): Boolean {
        if (!isPackageInstalled(context, packageName)) return false
        val probe = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(packageName)
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(probe, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(probe, 0)
        }
        return resolved != null
    }

    private fun launchExplicit(
        context: Context,
        uri: Uri,
        packageName: String,
        label: String,
        fallbackUsed: Boolean
    ): BrowserLaunchResult {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(packageName)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            BrowserLaunchResult(label, fallbackUsed, true)
        }.getOrElse {
            BrowserLaunchResult(label, fallbackUsed, false)
        }
    }
}
