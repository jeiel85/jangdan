package com.jeiel85.jangdan.view

import com.jeiel85.jangdan.core.Drum
import com.jeiel85.jangdan.core.Gear
import com.jeiel85.jangdan.core.Jangdan
import com.jeiel85.jangdan.core.Place as Yard
import com.jeiel85.jangdan.core.Trick

/** What things are called and what they do. */
object Words {
    fun name(p: Yard) = when (p) { Yard.VILLAGE -> "마을 마당"; Yard.MARKET -> "장터"; Yard.PASS -> "고갯마루"; Yard.PALACE -> "궁궐" }
    fun name(j: Jangdan) = when (j) { Jangdan.GUTGEORI -> "굿거리"; Jangdan.JAJINMORI -> "자진모리"; Jangdan.DONGSALPURI -> "동살풀이"; Jangdan.HWIMORI -> "휘모리" }
    fun name(t: Trick) = when (t) { Trick.SOE -> "꽹과리"; Trick.JING -> "징"; Trick.BUK -> "북"; Trick.SOGO -> "소고"; Trick.PIRI -> "태평소"; Trick.SANGMO -> "상모"; Trick.BEONA -> "버나"; Trick.EOREUM -> "어름사니"; Trick.LION -> "사자"; Trick.MASK -> "탈꾼"; Trick.SPARKS -> "줄불"; Trick.CAKES -> "떡장수" }
    fun effect(t: Trick) = when (t) {
        Trick.SOE -> "신명이 더 빨리 차요"; Trick.JING -> "마디 첫 박을 딱 맞추면 등불이 밝아져요"; Trick.BUK -> "양손으로 친 점수가 커져요"; Trick.SOGO -> "딱 맞는 박이 넓어져요"; Trick.PIRI -> "이어 칠수록 점수가 더 불어나요"; Trick.SANGMO -> "신명이 더 오래가요"
        Trick.BEONA -> "마당마다 실수 하나를 눈감아 줘요"; Trick.EOREUM -> "놓쳐도 이어 친 수가 절반은 남아요"; Trick.LION -> "두꺼비를 두드리면 더 많이 받아요"; Trick.MASK -> "돈주머니 도깨비가 더 자주 와요"; Trick.SPARKS -> "신명이 나면 등불도 밝아져요"; Trick.CAKES -> "마당이 끝나면 등불이 더 밝아져요"
    }
    fun name(g: Gear) = when (g) { Gear.OIL -> "등잔 기름"; Gear.SKIN -> "북 가죽"; Gear.BELL -> "방울"; Gear.GUIDE -> "길놀이 깃발"; Gear.PURSE -> "엽전 꾸러미" }
    fun effect(g: Gear, n: Int) = when (g) { Gear.OIL -> "놓쳐도 등불이 ${7 * n}% 덜 어두워져요"; Gear.SKIN -> "박자를 ${n}단계 더 너그럽게 받아요"; Gear.BELL -> "신명이 ${22 * n}% 찬 채로 시작해요"; Gear.GUIDE -> "놀이패 ${n}명과 함께 시작해요"; Gear.PURSE -> "끝나고 받는 엽전이 ${20 * n}% 늘어요" }
    fun name(d: Drum) = when (d) { Drum.PAULOWNIA -> "오동 장구"; Drum.PINE -> "소나무 장구"; Drum.CLAY -> "사기 장구"; Drum.GOURD -> "박 장구"; Drum.BRONZE -> "청동 장구"; Drum.LACQUER -> "자개 장구" }
    fun effect(d: Drum) = d.trick?.let { "'${name(it)}'${if (last(name(it))) "과" else "와"} 함께 시작해요" } ?: "처음부터 치던 것"
    /** Whether a word ends in a consonant. */
    private fun last(s: String) = s.last().let { it in '가'..'힣' && (it - '가') % 28 != 0 }
}
