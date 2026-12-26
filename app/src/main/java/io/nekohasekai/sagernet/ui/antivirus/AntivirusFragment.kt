package io.nekohasekai.sagernet.ui.antivirus

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ColorRes
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.nekohasekai.sagernet.BuildConfig
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.databinding.ItemAntivirusAppBinding
import io.nekohasekai.sagernet.databinding.ItemAntivirusCategoryBinding
import io.nekohasekai.sagernet.databinding.LayoutAntivirusBinding
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.ktx.readableMessage
import io.nekohasekai.sagernet.ktx.snackbar
import io.nekohasekai.sagernet.ui.ToolbarFragment
import io.nekohasekai.sagernet.utils.PackageCache
import io.nekohasekai.sagernet.widget.applyListInsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AntivirusFragment : ToolbarFragment(R.layout.layout_antivirus), Toolbar.OnMenuItemClickListener {

    private data class InstalledApp(
        val entry: AntivirusStore.Entry,
        val label: String,
        val icon: Drawable?,
    )

    private sealed class ListItem {
        data class Header(val category: AntivirusStore.Category, val count: Int) : ListItem()
        data class App(val app: InstalledApp) : ListItem()
    }

    private inner class AntivirusAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private var items: List<ListItem> = emptyList()

        fun submit(newItems: List<ListItem>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun getItemCount() = items.size

        override fun getItemViewType(position: Int) =
            if (items[position] is ListItem.Header) TYPE_HEADER else TYPE_APP

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
            if (viewType == TYPE_HEADER) {
                HeaderHolder(ItemAntivirusCategoryBinding.inflate(layoutInflater, parent, false))
            } else {
                AppHolder(ItemAntivirusAppBinding.inflate(layoutInflater, parent, false))
            }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val item = items[position]) {
                is ListItem.Header -> (holder as HeaderHolder).bind(item)
                is ListItem.App -> (holder as AppHolder).bind(item.app)
            }
        }
    }

    private inner class HeaderHolder(val item: ItemAntivirusCategoryBinding) :
        RecyclerView.ViewHolder(item.root) {

        fun bind(header: ListItem.Header) {
            val context = item.root.context
            item.categoryTitle.setText(categoryTitle(header.category))
            item.categoryDesc.setText(categoryDescription(header.category))
            item.categoryCount.text = header.count.toString()
            item.categoryDot.setBackgroundColor(ContextCompat.getColor(context, categoryColor(header.category)))
        }
    }

    private inner class AppHolder(val item: ItemAntivirusAppBinding) : RecyclerView.ViewHolder(item.root) {

        fun bind(app: InstalledApp) {
            item.appLabel.text = app.label
            item.appPackage.text = app.entry.packageName
            item.appIcon.setImageDrawable(
                app.icon ?: ContextCompat.getDrawable(item.root.context, R.drawable.ic_navigation_apps)
            )
            item.appRemove.setOnClickListener { removeApp(app.entry.packageName) }
        }
    }

    private lateinit var binding: LayoutAntivirusBinding
    private val adapter = AntivirusAdapter()
    private var catalog: AntivirusStore.Catalog? = null
    private var installedApps: List<InstalledApp> = emptyList()
    private var installedJob: Job? = null
    private var refreshJob: Job? = null
    private val uninstallQueue = ArrayDeque<String>()
    private var batchRemoving = false

    private val uninstallLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (batchRemoving) {
            if (result.resultCode == Activity.RESULT_OK && uninstallQueue.isNotEmpty()) {
                launchNextUninstall()
            } else {
                uninstallQueue.clear()
                batchRemoving = false
                loadInstalled()
            }
        } else {
            loadInstalled()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding = LayoutAntivirusBinding.bind(view)
        toolbar?.setTitle(R.string.menu_antivirus)
        toolbar?.inflateMenu(R.menu.antivirus_menu)
        toolbar?.setOnMenuItemClickListener(this)
        binding.antivirusList.layoutManager = LinearLayoutManager(requireContext())
        binding.antivirusList.adapter = adapter
        binding.antivirusList.applyListInsets()
        binding.antivirusRemoveAll.setOnClickListener { confirmRemoveAll() }
        loadCatalog()
    }

    override fun onResume() {
        super.onResume()
        if (catalog != null) loadInstalled()
    }

    override fun onDestroyView() {
        installedJob?.cancel()
        refreshJob?.cancel()
        super.onDestroyView()
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_antivirus_refresh) {
            refreshList()
            return true
        }
        return false
    }

    private fun loadCatalog() {
        val appContext = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) { AntivirusStore.load(appContext) }
                if (!isAdded) return@launch
                catalog = loaded
                AntivirusStore.syncExclusions(loaded)
                loadInstalled()
            } catch (e: Exception) {
                Logs.w(e)
                if (isAdded) snackbar(getString(R.string.antivirus_refresh_failed, e.readableMessage)).show()
            }
        }
    }

    private fun loadInstalled() {
        val loadedCatalog = catalog ?: return
        val appContext = context?.applicationContext ?: return
        installedJob?.cancel()
        installedJob = viewLifecycleOwner.lifecycleScope.launch {
            val entries = withContext(Dispatchers.IO) {
                val snapshot = PackageCache.reload()
                val pm = appContext.packageManager
                loadedCatalog.entries.mapNotNull { entry ->
                    if (entry.packageName == BuildConfig.APPLICATION_ID) return@mapNotNull null
                    val info = snapshot.installedApps[entry.packageName] ?: return@mapNotNull null
                    InstalledApp(
                        entry,
                        info.loadLabel(pm).toString(),
                        runCatching { info.loadIcon(pm) }.getOrNull(),
                    )
                }
            }
            if (!isAdded) return@launch
            installedApps = entries
            val items = buildItems(entries)
            adapter.submit(items)
            binding.antivirusEmpty.isVisible = items.isEmpty()
            binding.antivirusList.isVisible = items.isNotEmpty()
            binding.antivirusRemoveAll.isVisible = entries.isNotEmpty()
            binding.antivirusSummary.text = if (entries.isEmpty()) {
                getString(R.string.antivirus_summary_none)
            } else {
                getString(R.string.antivirus_summary_found, entries.size)
            }
            binding.antivirusCaption.text = if (loadedCatalog.updated.isNotEmpty()) {
                getString(R.string.antivirus_caption_updated, loadedCatalog.entries.size, loadedCatalog.updated)
            } else {
                getString(R.string.antivirus_caption, loadedCatalog.entries.size)
            }
        }
    }

    private fun buildItems(entries: List<InstalledApp>): List<ListItem> {
        val grouped = entries.groupBy { it.entry.category }
        val items = ArrayList<ListItem>()
        for (category in AntivirusStore.Category.values()) {
            val apps = grouped[category]?.sortedWith(compareBy<InstalledApp> { it.label.lowercase() }) ?: continue
            if (apps.isEmpty()) continue
            items.add(ListItem.Header(category, apps.size))
            apps.mapTo(items) { ListItem.App(it) }
        }
        return items
    }

    private fun refreshList() {
        if (refreshJob?.isActive == true) return
        val appContext = context?.applicationContext ?: return
        val item = toolbar?.menu?.findItem(R.id.action_antivirus_refresh)
        refreshJob = viewLifecycleOwner.lifecycleScope.launch {
            item?.isEnabled = false
            try {
                val updated = withContext(Dispatchers.IO) { AntivirusStore.refresh(appContext) }
                if (!isAdded) return@launch
                catalog = updated
                AntivirusStore.syncExclusions(updated)
                loadInstalled()
                snackbar(getString(R.string.antivirus_refresh_success, updated.entries.size)).show()
            } catch (e: Exception) {
                Logs.w(e)
                if (isAdded) snackbar(getString(R.string.antivirus_refresh_failed, e.readableMessage)).show()
            } finally {
                item?.isEnabled = true
            }
        }
    }

    private fun removeApp(packageName: String) {
        batchRemoving = false
        uninstallQueue.clear()
        if (!launchUninstall(packageName)) {
            snackbar(R.string.antivirus_remove_failed).show()
        }
    }

    private fun confirmRemoveAll() {
        val packages = installedApps.map { it.entry.packageName }
        if (packages.isEmpty()) return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.antivirus_remove_all_title)
            .setMessage(getString(R.string.antivirus_remove_all_message, packages.size))
            .setNegativeButton(R.string.no, null)
            .setPositiveButton(R.string.yes) { _, _ ->
                uninstallQueue.clear()
                uninstallQueue.addAll(packages)
                batchRemoving = true
                launchNextUninstall()
            }
            .show()
    }

    private fun launchNextUninstall() {
        while (uninstallQueue.isNotEmpty()) {
            if (launchUninstall(uninstallQueue.removeFirst())) return
        }
        batchRemoving = false
        snackbar(R.string.antivirus_remove_failed).show()
    }

    private fun launchUninstall(packageName: String): Boolean {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", packageName, null))
            .putExtra(Intent.EXTRA_RETURN_RESULT, true)
        return try {
            uninstallLauncher.launch(intent)
            true
        } catch (e: ActivityNotFoundException) {
            Logs.w(e)
            false
        }
    }

    private fun categoryTitle(category: AntivirusStore.Category): Int = when (category) {
        AntivirusStore.Category.MAX -> R.string.antivirus_category_max
        AntivirusStore.Category.RED -> R.string.antivirus_category_red
        AntivirusStore.Category.YELLOW -> R.string.antivirus_category_yellow
        AntivirusStore.Category.GREEN -> R.string.antivirus_category_green
    }

    private fun categoryDescription(category: AntivirusStore.Category): Int = when (category) {
        AntivirusStore.Category.MAX -> R.string.antivirus_desc_max
        AntivirusStore.Category.RED -> R.string.antivirus_desc_red
        AntivirusStore.Category.YELLOW -> R.string.antivirus_desc_yellow
        AntivirusStore.Category.GREEN -> R.string.antivirus_desc_green
    }

    @ColorRes
    private fun categoryColor(category: AntivirusStore.Category): Int = when (category) {
        AntivirusStore.Category.MAX -> R.color.material_red_700
        AntivirusStore.Category.RED -> R.color.material_red_500
        AntivirusStore.Category.YELLOW -> R.color.material_amber_700
        AntivirusStore.Category.GREEN -> R.color.material_green_500
    }

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_APP = 1
    }
}
