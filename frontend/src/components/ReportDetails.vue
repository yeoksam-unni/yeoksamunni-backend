<script setup>
// 리포트의 추천 시술, 상담 질문, 안내. 내 리포트와 메일로 받은 리포트가 같이 씀
import { filterName } from '../design'

defineProps({ report: { type: Object, required: true } })
</script>

<template>
  <h2>상담해볼 시술</h2>
  <p v-if="!report.recommendations.length" class="sub">연결된 시술이 없어요. 상담 때 직접 물어보세요.</p>
  <ul class="cards">
    <li v-for="r in report.recommendations" :key="r.procedureId" class="card">
      <small class="sub">{{ r.category }}</small>
      <div class="title-row"><h3>{{ r.name }}</h3><span v-if="r.level" :class="['level', { strong: r.level === '추천' }]">{{ r.level }}</span></div>
      <p>{{ r.reason ?? `${r.reasonFilters.map(filterName).join(', ')} 때문에 골랐어요` }}</p>
      <dl class="facts">
        <template v-if="r.cost"><dt>비용</dt><dd>약 {{ r.cost }}<template v-if="r.costBasis"> ({{ r.costBasis }})</template></dd></template>
        <dt>유지기간</dt><dd>{{ r.duration ?? '상담 때 확인' }}</dd>
        <dt>회복기간</dt><dd>{{ r.downtime ?? '상담 때 확인' }}</dd>
      </dl>
      <p v-if="r.alternatives.length" class="sub">비슷한 시술: {{ r.alternatives.join(', ') }}</p>
    </li>
  </ul>

  <template v-if="report.questions.length">
    <h2>피부과에서 물어볼 질문</h2>
    <ul class="questions"><li v-for="q in report.questions" :key="q.question">{{ q.question }}</li></ul>
  </template>

  <p class="notice sub">{{ report.notice }} 편집한 사진은 시뮬레이션이라 실제 결과와 달라요.</p>
</template>
