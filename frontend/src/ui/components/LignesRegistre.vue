<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'

const toile = ref<HTMLCanvasElement | null>(null)
let observateur: ResizeObserver | undefined

// Surface gravée par des lignes successives. Le dessin ne se recalcule qu'au redimensionnement.
function dessiner() {
  const canvas = toile.value
  const ctx = canvas?.getContext('2d')
  if (!canvas || !ctx) return
  const { width, height } = canvas.getBoundingClientRect()
  if (!width || !height) return
  const ratio = Math.min(window.devicePixelRatio || 1, 2)
  canvas.width = Math.round(width * ratio)
  canvas.height = Math.round(height * ratio)
  ctx.scale(canvas.width / 720, canvas.height / 270)

  function point(u: number, profondeur: number) {
    const pli = Math.sin(u * 7.5 - profondeur * 2.45)
    const courbe = Math.sin(u * 3.9 + profondeur * 4.2)
    return {
      x: -55 + u * 830 + Math.sin(profondeur * Math.PI) * 32 * Math.sin(u * 4),
      y: 145 + pli * (33 + 49 * u) + courbe * 25 + profondeur * 102 - u * 58,
    }
  }

  for (let i = 0; i < 96; i++) {
    const t = i / 95
    const trait = ctx.createLinearGradient(0, 0, 720, 30)
    const reflet = (1 + Math.cos(t * 12 - 1)) / 2
    trait.addColorStop(0, 'rgba(144, 106, 52, 0)')
    trait.addColorStop(0.19, 'rgba(175, 130, 65, .25)')
    trait.addColorStop(0.48, `rgba(246, 202, 125, ${0.42 + reflet * 0.53})`)
    trait.addColorStop(0.74, `rgba(209, 157, 85, ${0.42 + reflet * 0.4})`)
    trait.addColorStop(1, 'rgba(221, 175, 106, .75)')
    ctx.beginPath()
    for (let j = 0; j <= 175; j++) {
      const p = point(j / 175, t)
      if (j === 0) ctx.moveTo(p.x, p.y)
      else ctx.lineTo(p.x, p.y)
    }
    ctx.lineWidth = i % 12 === 0 ? 1 : 0.72
    ctx.strokeStyle = trait
    ctx.stroke()
  }
}
onMounted(() => {
  if (!toile.value) return
  observateur = new ResizeObserver(dessiner)
  observateur.observe(toile.value)
})
onUnmounted(() => observateur?.disconnect())
</script>

<template><canvas ref="toile" class="gravure" aria-hidden="true"></canvas></template>
