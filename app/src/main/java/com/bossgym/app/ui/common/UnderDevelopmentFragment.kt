package com.bossgym.app.ui.common

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import com.bossgym.app.databinding.FragmentUnderDevelopmentBinding

/**
 * Заглушка для экранов, которые ещё не реализованы.
 *
 * Пустой экран без объяснений выглядит как ошибка, поэтому каждая заглушка
 * явно говорит, что раздел в разработке, и коротко — что здесь появится.
 */
abstract class UnderDevelopmentFragment : Fragment() {

    /** Заголовок экрана в шапке. */
    @get:StringRes
    protected abstract val titleRes: Int

    /** Описание будущего содержимого. */
    @get:StringRes
    protected abstract val subtitleRes: Int

    private var _binding: FragmentUnderDevelopmentBinding? = null
    private val binding get() = requireNotNull(_binding)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentUnderDevelopmentBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.tvScreenTitle.setText(titleRes)
        binding.tvStubSubtitle.setText(subtitleRes)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Ссылку на разметку нужно отпустить вместе с View, иначе фрагмент
        // удержит её после пересоздания и получится утечка.
        _binding = null
    }
}
