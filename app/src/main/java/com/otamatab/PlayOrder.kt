/*
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Ported to Kotlin from alphaTab's MidiPlaybackController, RepeatGroup and Score (https://github.com/CoderLine/alphaTab),
 * Copyright (c) the alphaTab contributors. Unlike the rest of OtamaTab (MIT), this file is under the MPL 2.0.
 */
package com.otamatab

import com.otamatab.GuitarPro.Signs

/** The order Guitar Pro plays the bars in: repeats, alternate endings and the D.C., D.S., Coda and Fine jumps. */
object PlayOrder {
    /** A D.C. or D.S.: where it goes back to ([target], null = the start), where it stops ([until]) and where it then goes on ([then], null = the end). */
    private class Jump(val sign: String, val target: String?, val until: String?, val then: String?)
    private val JUMPS = listOf("DaCapo" to null, "DaSegno" to "Segno", "DaSegnoSegno" to "SegnoSegno").flatMap { (j, t) ->
        listOf(Jump(j, t, null, null), Jump(j + "AlCoda", t, "DaCoda", "Coda"), Jump(j + "AlDoubleCoda", t, "DaDoubleCoda", "DoubleCoda"), Jump(j + "AlFine", t, "Fine", null))
    }

    private class Group(val opening: Int) { val closings = mutableListOf<Int>(); var hasEndings = false }

    /** A repeat being played. After a jump it plays once more as its last pass: no going back, only the last ending. */
    private class Playing(val g: Group, private val signs: List<Signs>, last: Boolean) {
        private val done = IntArray(g.closings.size) { if (last) maxOf(0, signs[g.closings[it]].times - 1) else 0 }
        private var pass = if (last) done.maxOrNull() ?: 0 else 0
        private var endings = 0  // a bar without its own endings keeps those of the bar before
        fun plays(i: Int): Boolean {
            if (signs[i].endings != 0) endings = signs[i].endings
            return endings == 0 || pass < 31 && endings and (1 shl pass) != 0
        }
        /** At the closing sign [i]: true = go back to the opening. Sets [finished] after the last closing. */
        var finished = false; private set
        fun back(i: Int, played: Boolean): Boolean {
            val lastClosing = i == g.closings.last()
            if (g.hasEndings) {
                // Closings in skipped endings do not count, except the last: some files only mark that one.
                if (!played && !lastClosing) return false
                if (pass < signs[i].times - 1) { pass++; endings = 0; return true }
            } else {
                val c = g.closings.indexOf(i)
                if (c < 0) return false
                if (done[c] < signs[i].times - 1) {
                    done[c]++; endings = 0
                    for (e in 0 until c) done[e] = 0  // a later sign repeats the earlier ones again
                    return true
                }
            }
            finished = lastClosing
            return false
        }
        fun willRepeat(i: Int) = g.closings.withIndex().any { (c, b) -> b >= i && (if (g.hasEndings) pass else done[c]) < signs[b].times - 1 }
    }

    /** The bars of [signs] in the order they are heard; past [max] bars, a broken file, they are played once in order. */
    fun of(signs: List<Signs>, max: Int): List<Int> {
        // Which repeat each bar belongs to. A start sign inside an open repeat opens one inside it.
        val groupOf = arrayOfNulls<Group>(signs.size)
        val open = mutableListOf<Group>()
        var current: Group? = null; var started = 0
        for ((i, s) in signs.withIndex()) {
            if (s.start) {
                if (current?.closings?.isNotEmpty() == true) { open.removeAt(open.lastIndex); started-- }
                current = Group(i).also { open.add(it) }; started++
            } else if (current == null) current = Group(i).also { open.add(it) }
            val g = current
            groupOf[i] = g
            if (s.endings != 0) g.hasEndings = true
            if (s.times > 1) {
                g.closings += i
                if (started > 1) { open.removeAt(open.lastIndex); started--; current = open.lastOrNull() }
            }
        }
        // shortcut: GP4 "up to ending N" signs set hasEndings only on their own bars, same as alphaTab, fine for real files.
        fun find(mark: String, from: Int, backFirst: Boolean): Int {
            val steps = if (backFirst) listOf(from downTo 0, from until signs.size) else listOf(from until signs.size, from downTo 0)
            return steps.firstNotNullOfOrNull { r -> r.firstOrNull { mark in signs[it].marks } } ?: -1
        }

        val out = mutableListOf<Int>()
        val stack = mutableListOf<Playing>()
        var jump: Jump? = null
        val taken = mutableSetOf<Int>()  // each D.C. or D.S. is followed once
        var i = 0; var visits = 0
        while (i < signs.size) {
            if (out.size > max || ++visits > 4 * max) return signs.indices.toList()  // a broken file; better without repeats than endless
            val g = groupOf[i]!!
            if (g.closings.isNotEmpty() && stack.none { it.g === g } && (i == g.opening || jump != null && i <= g.closings.last()))
                stack += Playing(g, signs, last = jump != null)
            val played = stack.lastOrNull()?.plays(i) ?: true
            if (played) out += i
            val marks = signs[i].marks
            if (played && marks.isNotEmpty()) {
                val j = jump
                if (j == null) {
                    // Inside a repeat the jump waits for its last pass.
                    if (i !in taken && stack.none { it.willRepeat(i) }) {
                        val to = JUMPS.filter { it.sign in marks }.firstNotNullOfOrNull { jp -> (jp.target?.let { find(it, i, true) } ?: 0).takeIf { it >= 0 }?.let { jp to it } }
                        if (to != null) { taken += i; jump = to.first; stack.clear(); i = to.second; continue }
                    }
                } else if (j.until != null && j.until in marks) {
                    if (j.then == null) break  // Fine
                    val coda = find(j.then, i, false)
                    if (coda >= 0) { jump = null; stack.clear(); i = coda; continue }
                }
            }
            val p = stack.lastOrNull()
            if (p != null && signs[i].times > 1) {
                if (p.back(i, played)) { i = p.g.opening; continue }
                if (p.finished) stack.removeAt(stack.lastIndex)
            }
            i++
        }
        return out
    }
}
