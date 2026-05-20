package com.nammahaadi.app.ui.leaderboard

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.nammahaadi.app.data.model.UserStats
import com.nammahaadi.app.data.repository.PathRepository
import com.nammahaadi.app.databinding.FragmentLeaderboardBinding
import com.nammahaadi.app.databinding.ItemLeaderboardBinding
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

class LeaderboardViewModel : ViewModel() {
    private val repository = PathRepository()
    val leaderboard = repository.observeLeaderboard().catch { emit(emptyList()) }
}

class LeaderboardAdapter : ListAdapter<UserStats, LeaderboardAdapter.VH>(DIFF) {
    var currentUserId = ""
    class VH(val b: ItemLeaderboardBinding) : RecyclerView.ViewHolder(b.root)
    override fun onCreateViewHolder(p: ViewGroup, t: Int) =
        VH(ItemLeaderboardBinding.inflate(LayoutInflater.from(p.context), p, false))
    override fun onBindViewHolder(h: VH, pos: Int) {
        val u = getItem(pos)
        h.b.tvRank.text = when (pos + 1) { 1 -> "🥇"; 2 -> "🥈"; 3 -> "🥉"; else -> "#${pos+1}" }
        h.b.tvName.text = u.displayName
        h.b.tvScore.text = "${u.score} pts"
        h.b.tvDetails.text = "${u.pathsReported} paths added • ${u.pathsUpdated} updates"
        h.b.root.setBackgroundColor(if (u.uid == currentUserId) Color.parseColor("#C8E6C9") else Color.TRANSPARENT)
    }
    companion object {
        val DIFF = object : DiffUtil.ItemCallback<UserStats>() {
            override fun areItemsTheSame(a: UserStats, b: UserStats) = a.uid == b.uid
            override fun areContentsTheSame(a: UserStats, b: UserStats) = a == b
        }
    }
}

class LeaderboardFragment : Fragment() {
    private var _b: FragmentLeaderboardBinding? = null
    private val b get() = _b!!
    private val vm: LeaderboardViewModel by viewModels()
    private val adapter = LeaderboardAdapter()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentLeaderboardBinding.inflate(i, c, false); return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter.currentUserId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        b.recyclerLeaderboard.layoutManager = LinearLayoutManager(requireContext())
        b.recyclerLeaderboard.adapter = adapter
        vm.leaderboard
            .onEach { users ->
                b.progressBar.visibility = View.GONE
                b.tvEmpty.visibility = if (users.isEmpty()) View.VISIBLE else View.GONE
                adapter.submitList(users)
            }
            .catch { b.tvEmpty.visibility = View.VISIBLE }
            .launchIn(viewLifecycleOwner.lifecycleScope)
    }

    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
