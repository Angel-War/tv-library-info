package com.zhe.tv.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.zhe.tv.R

/**
 * تبويب "المساعدة": شرح الاستخدام خطوة بخطوة، بالعربي.
 * النص نفسه في res/values/strings.xml (help_text) لتسهيل تعديله.
 */
class HelpFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        return inflater.inflate(R.layout.fragment_help, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<TextView>(R.id.help_text).text = getString(R.string.help_text)
    }
}
