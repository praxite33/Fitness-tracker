package com.ironfrog.tracker

import android.app.Application
import com.ironfrog.tracker.data.Repository

class IronFrogApplication : Application() {
    val repo: Repository by lazy { Repository(this) }
}
