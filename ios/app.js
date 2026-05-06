const STEP_ALL = "전체 점검";
const STORE_SAVED = "forest-checklist-ios-saved-v1";
const STORE_DRAFT_PREFIX = "forest-checklist-ios-draft-";

const ROLES = ["공무원", "설계자", "감독관", "사업시행자", "감리자"];
const OPERATIONS = [
  "조림사업",
  "풀베기",
  "덩굴제거",
  "어린나무가꾸기",
  "가지치기",
  "솎아베기",
  "천연림보육",
  "천연림개량",
  "산불예방 숲가꾸기",
  "공익림기능증진"
];
const STATUS = ["적합", "조건부", "부적합", "해당없음", "확인불가"];
const META_FIELDS = [
  ["project", "사업명"],
  ["location", "위치 / 임반"],
  ["area", "면적"],
  ["inspector", "점검자"],
  ["date", "점검일"],
  ["note", "비고"]
];

const app = document.getElementById("app");
let state = {
  screen: "role",
  role: "",
  operation: "",
  step: STEP_ALL,
  sort: "created"
};
let draft = emptyDraft();

function group(title, ...items) {
  return { title, items };
}

function emptyDraft() {
  return {
    meta: {
      project: "",
      location: "",
      area: "",
      inspector: "",
      date: todayText(),
      note: ""
    },
    answers: {}
  };
}

function todayText() {
  const now = new Date();
  const month = String(now.getMonth() + 1).padStart(2, "0");
  const day = String(now.getDate()).padStart(2, "0");
  return `${now.getFullYear()}-${month}-${day}`;
}

function stepsForRole(role) {
  if (role === "공무원") {
    return ["계획 수립", "대상지·예산 검토", "이해관계자·민원", "준공·사후관리"];
  }
  if (role === "설계자") {
    return ["기초자료 반영", "사업유형별 설계", "작업방법·장비", "산물처리", "안전관리", "수량·도면"];
  }
  if (role === "감독관") {
    return ["설계도서 검토", "현장·경계 검증", "수량·단가 검토", "안전·환경 검토", "준공검사"];
  }
  if (role === "사업시행자") {
    return ["착수 전", "경계표시", "인력·장비", "작업 표준", "산물처리", "안전관리", "기록관리", "완료·준공"];
  }
  return ["계약·설계도서 검토", "공종별 품질 확인", "안전·공정 점검", "설계변경", "최종 검수"];
}

function buildChecklistGroups(role, operation) {
  const groups = [];
  stepsForRole(role).forEach((step) => {
    roleStepGroups(role, operation, step).forEach((entry) => {
      groups.push(group(`${step} - ${entry.title}`, ...entry.items));
    });
    contextGroups(operation, step).forEach((entry) => {
      groups.push(group(`${step} - ${entry.title}`, ...entry.items));
    });
  });
  addIf(groups, standardPlotGroup(operation));
  addIf(groups, selectionGroup(operation));
  addIf(groups, pruningGroup(operation));
  groups.push(
    group(
      "판정 및 시정조치",
      "조건부·부적합 항목의 지적사항과 보완내용을 기록했는가",
      "시정조치 담당자, 기한, 확인방법을 정했는가",
      "확인불가 항목의 추가자료와 현장 재확인 필요사항을 정리했는가",
      "사진, GPS, 문서, 도면, 계측값 등 증빙자료가 점검결과와 연결되는가"
    ),
    group(
      "기본 확인",
      "사업명, 위치, 면적, 점검자, 점검일이 기록되어 있는가",
      "선택한 역할, 작업종, 점검 범위가 현재 점검 목적과 일치하는가",
      "작업구역, 제외구역, 위험구역을 현장 또는 도면에서 확인했는가",
      "점검 결과에 필요한 사진, GPS, 문서, 도면, 계측값 등 증빙 확보가 가능한가"
    )
  );
  return groups;
}

function addIf(groups, entry) {
  if (entry) {
    groups.push(entry);
  }
}

function roleStepGroups(role, operation, step) {
  if (role === "공무원") {
    if (step === "계획 수립") {
      return [
        group(
          "사업 목적 및 필요성",
          "산림기능과 사업목표가 일치하는가",
          "선택한 작업종이 대상지 생육단계와 현장 문제에 적합한가",
          "사업 미실시에 따른 생장저하, 재해위험, 민원 가능성을 검토했는가",
          "사업시기와 기상조건이 작업 목적에 맞는가"
        ),
        operationPlanGroup(operation)
      ];
    }
    if (step === "대상지·예산 검토") {
      return [
        group(
          "사업면적 및 위치",
          "행정구역, 지번·산번, 필지 경계, 소유구분을 확인했는가",
          "지적도, 임야도, GIS, 현장 실측 면적의 차이를 검토했는가",
          "암반, 절벽, 습지, 보호구역 등 제외구역을 반영했는가",
          "임도, 작업임도, 마을길, 비상차량 진입 가능성을 검토했는가"
        ),
        group(
          "예산 편성 및 단가",
          "표준단가, 노임단가, 장비단가, 최근 유사사업 계약단가를 확인했는가",
          "작업강도, 경사, 밀도, 접근성, 위험도에 따른 공수를 반영했는가",
          "공종별 단가와 물량을 분리했는가",
          "국비·지방비·자부담 등 재원 구조와 보조기준을 확인했는가"
        )
      ];
    }
    if (step === "이해관계자·민원") {
      return [
        group(
          "이해관계자 의견 수렴",
          "산주 연락처, 소유권, 동의서, 요구사항을 확인했는가",
          "주민대표와 생활권 인접 주민에게 작업시기와 안전대책을 안내했는가",
          "지자체, 산림조합, 소방서, 한전·통신사, 보호구역 관리기관 협의 필요성을 검토했는가",
          "회의록, 면담기록, 공문 회신, 사진, GIS 민원구역 표시를 남겼는가"
        )
      ];
    }
    return [
      group(
        "준공·사후관리",
        "사업 전·후 사진, GPS 폴리곤, 생장지표 조사 계획이 있는가",
        "반복관리 필요 여부와 사후관리 시점을 정했는가",
        "산불연료, 산사태, 토사유출, 위험목 등 재해요인을 사후 점검하는가",
        "모니터링 결과를 다음 연도 사업선정, 단가, 공수, 작업방법 개선에 반영하는가"
      ),
      operationMaterialGroup(operation)
    ];
  }

  if (role === "설계자") {
    if (step === "기초자료 반영") {
      return [
        group(
          "사업대상지 기초자료",
          "행정구역, 지번·산번, 소유구분을 설계도서에 정확히 반영했는가",
          "임상도, 임분구조도, 경사도, 사면향, 표고, 토양도, 배수도, 토심 자료를 반영했는가",
          "산불취약지도, 산사태위험지도, 보호지역 중첩 여부를 확인했는가",
          "수종, 수령, 잔존본수, 하층식생, 덩굴류, 고사목, 병해충 피해를 현장조사했는가"
        )
      ];
    }
    if (step === "사업유형별 설계") {
      return [
        group(
          "전체 공통 설계 적합성",
          "사업유형 선정이 임분 상태, 생육단계, 조림 이력과 일치하는가",
          "현장 경사도, 지형, 식생, 토양조건과 공법이 일치하는가",
          "제외구역, 접근성, 안전관리 요구사항, 재해취약지를 반영했는가",
          "시방서, 도면, 내역서가 서로 일치하는가"
        ),
        operationDesignGroup(operation)
      ];
    }
    if (step === "작업방법·장비") {
      return [
        group(
          "작업방법 및 장비선정",
          "산림기술기준, 숲가꾸기 시행지침, 지속가능한 산림자원 관리지침을 적용했는가",
          "완경사, 중경사, 급경사, 암반, 절벽, 습지 등 지형별 공법을 구분했는가",
          "소형장비와 기계장비 투입 필요성과 가능구간을 구분했는가",
          "장비 진입로, 회차 공간, 진입 불가구간 대체공법을 반영했는가"
        ),
        operationExecutionGroup(operation)
      ];
    }
    if (step === "산물처리") {
      return [
        group(
          "산물처리 및 활용계획",
          "집재, 집적, 현장파쇄, 반출, 임내 잔존 허용 기준을 설계에 반영했는가",
          "임의 소각, 하천·절개부 투기 금지를 반영했는가",
          "바이오매스, 용재, 펄프재, 칩재 등 활용 가능성을 검토했는가",
          "임도, 집재로, 운재거리, 차량 접근 가능성을 검토했는가"
        ),
        operationMaterialGroup(operation)
      ];
    }
    if (step === "안전관리") {
      return [
        group(
          "안전관리 계획 반영",
          "작업종별 안전조치와 공정별 위험요인을 설계에 반영했는가",
          "급경사지, 암반지, 절벽, 위험목, 낙석, 생활권, 등산로, 전선·통신선을 조사했는가",
          "위험구역과 제한구역을 도면에 명확히 표시했는가",
          "내역서에 안전시설, 표지, 교육비, 장비 안전점검, 통제비용을 반영했는가"
        )
      ];
    }
    return [
      group(
        "예산내역 및 수량 산출",
        "면적, 본수, 작업량, 표준단가, 노임단가, 장비단가 출처를 명시했는가",
        "작업공법별 산출근거를 분리했는가",
        "GIS, 지적도, 도면, 현장 실측이 일치하는가",
        "단위별 산정 방식과 공수가 현실적인가"
      ),
      group(
        "도면·설계도서 명확성",
        "표지, 목차, 일반사항, 위치도, 배치도, 구획도, 범례, 축척, 좌표체계를 포함했는가",
        "사업구역, 제외구역, 위험구역, 공종별 작업구역이 명확히 표시되어 있는가",
        "작업방향, 장비 진입 가능구간, 집재장 위치를 필요한 경우 표시했는가",
        "도면의 면적·공법과 내역서·시방서가 일치하는가"
      )
    ];
  }

  if (role === "감독관") {
    if (step === "설계도서 검토") {
      return [
        group(
          "설계도서 구성 적정성",
          "표지, 총괄, 설계설명서, 도면, 내역, 시방서가 모두 포함되어 있는가",
          "작성 연도, 버전, 수정 이력이 명확한가",
          "축척, 기호, 범례, 방향, 좌표체계가 통일되어 있는가",
          "도면, 설명서, 내역서 간 누락·중복·불일치가 없는가"
        ),
        operationDesignGroup(operation)
      ];
    }
    if (step === "현장·경계 검증") {
      return [
        group(
          "사업구역 및 현장 반영 검증",
          "도면상의 사업구역 경계가 지적도, 임야도, GIS 자료와 일치하는가",
          "제외구역이 명확히 표기되어 있는가",
          "현장 수종, 밀도, 지형과 도면의 경계·면적이 실제와 부합하는가",
          "공종별 구역과 작업방법이 도면·시방서에 일관되게 표시되어 있는가"
        ),
        operationExecutionGroup(operation)
      ];
    }
    if (step === "수량·단가 검토") {
      return [
        group(
          "내역서·수량·단가",
          "도면의 면적·물량과 내역서의 산출수량이 일치하는가",
          "도면상의 공종과 내역서 공종이 일치하는가",
          "단가 적용이 현행 기준과 일치하는가",
          "지형·난이도 보정과 인력·장비 공수가 과다·과소 산정되지 않았는가"
        )
      ];
    }
    if (step === "안전·환경 검토") {
      return [
        group(
          "위험구역 및 안전·환경",
          "급경사지, 낙석우려지, 생활권, 전선, 등산로, 산불위험구역이 표시되어 있는가",
          "안전시설, 표지판, 펜스, 통제선이 설계도서에 반영되어 있는가",
          "보호종, 하천, 습지, 완충대, 침식 우려구간 보전공법을 반영했는가",
          "산물 발생량, 처리방식, 집적지, 반출경로가 현실적인가"
        ),
        operationMaterialGroup(operation)
      ];
    }
    return [
      group(
        "준공검사",
        "설계도면과 실제 작업구역이 일치하는가",
        "미시공, 누락, 과시공, 불필요한 제거가 없는가",
        "작업품질, 산물처리, 환경보전, 안전시설 정리 상태가 기준에 맞는가",
        "작업 전·후 사진, GPS 기록, 작업일지, 준공도면, 정산자료가 완비되었는가"
      ),
      operationQualityGroup(operation)
    ];
  }

  if (role === "사업시행자") {
    if (step === "착수 전") {
      return [
        group(
          "착수 전 사전검토",
          "최신 설계도면, 사업구역, 구획, 경계, 공종, 면적, 작업방법을 확보했는가",
          "제외구역, 위험구역, 경사, 임상, 밀도를 현장에서 재확인했는가",
          "임도, 작업임도, 마을길, 장비 진입, 산물 이동·반출 경로를 확인했는가",
          "착수계, 보험, 계약서, 기술자 배치 기준을 충족했는가"
        ),
        operationPlanGroup(operation)
      ];
    }
    if (step === "경계표시") {
      return [
        group(
          "작업구역 경계표시",
          "최신 배치도, 구획도, 좌표도와 경계 좌표가 일치하는가",
          "경계지점을 현장에서 직접 확인하고 GPS 또는 앱으로 검정했는가",
          "구역별 공종 경계를 명확히 파악했는가",
          "경계 테이프, 말뚝, 로프 설치 시 주민·등산객 안전을 확보했는가"
        )
      ];
    }
    if (step === "인력·장비") {
      return [
        group(
          "작업인력 및 장비 투입",
          "공종별 필요한 인력 기준을 충족했는가",
          "동력장비 작업자의 숙련도와 기능등급을 확인했는가",
          "필수 장비와 예비장비, 연료, 오일, 날 상태를 점검했는가",
          "작업자 동선과 장비 동선을 분리하고 비상 진입동선을 확보했는가"
        )
      ];
    }
    if (step === "작업 표준") {
      return [
        group(
          "작업 표준 준수",
          "숲가꾸기 시행지침, 산림기술기준, 설계도면, 시방서 기준을 준수했는가",
          "작업구역 경계 내에서만 작업하고 제외구역을 작업하지 않았는가",
          "작업자 간 최소 안전거리를 확보했는가",
          "벌도 방향을 설정하고 잔존목 손상을 최소화했는가"
        ),
        operationExecutionGroup(operation)
      ];
    }
    if (step === "산물처리") {
      return [
        group(
          "임목 및 산물 처리",
          "산물 집적 위치가 설계 기준과 일치하는가",
          "반출, 파쇄, 현장 집적 등 처리방식을 준수했는가",
          "벌채목, 가지, 파쇄물이 하천·도로로 유입되지 않도록 조치했는가",
          "산불 위험을 높이는 잔재물을 방치하지 않았는가"
        ),
        operationMaterialGroup(operation)
      ];
    }
    if (step === "안전관리") {
      return [
        group(
          "작업 안전관리",
          "안전관리계획서, 비상대응, 역할분담을 준비했는가",
          "작업책임자와 안전담당자를 배치했는가",
          "동력장비 안전교육과 일일 안전회의를 실시했는가",
          "건조주의보, 강풍, 호우, 산불조심기간의 작업중지 기준을 이행했는가"
        )
      ];
    }
    if (step === "기록관리") {
      return [
        group(
          "작업일지 및 기록관리",
          "일일 작업일지를 작성했는가",
          "작업 전·후 비교 사진을 공종별·구간별로 촬영했는가",
          "GPS 기반 작업구역, 작업량, 집재로, 산물처리 위치를 기록했는가",
          "지적사항 처리계획과 완료사진을 남겼는가"
        )
      ];
    }
    return [
      group(
        "작업 완료 및 준공 대응",
        "설계도면과 작업구역이 일치하고 미시공·과시공이 없는가",
        "하층식생, 보호종, 자생식생 훼손이 없는가",
        "잔재물, 하천·습지·도로 유입, 집적지 정리를 확인했는가",
        "계약서, 작업일지, GPS 기록, 사진, 산물처리 내역, 준공보고서를 준비했는가"
      ),
      operationQualityGroup(operation)
    ];
  }

  if (step === "계약·설계도서 검토") {
    return [
      group(
        "계약·설계도서 적정성",
        "사업구역, 경계, 면적, 축척, 좌표, 범례, 구간 구분이 명확한가",
        "현장 경사, 능선, 계류부, 위험구역, 보호종, 등산로가 도면과 일치하는가",
        "도면, 시방서, 내역서 간 충돌·누락·중복이 없는가",
        "설계변경 발생 가능 구간이 표시되어 있는가"
      ),
      operationDesignGroup(operation)
    ];
  }
  if (step === "공종별 품질 확인") {
    return [
      group(
        "전 공종 공통 품질",
        "공종별 표준과 산림기술기준을 준수했는가",
        "공종 구간이 정확히 이행되었는가",
        "작업구역 경계 내에서만 작업했는가",
        "과시공 또는 미시공이 없는가"
      ),
      operationQualityGroup(operation)
    ];
  }
  if (step === "안전·공정 점검") {
    return [
      group(
        "작업 안전관리 점검",
        "안전관리계획서, 책임자, 현장대리인, 교육이력, 비상연락망을 확인했는가",
        "동력장비 안전기준을 준수하는가",
        "작업자 간 안전거리와 주민·등산객 보호 조치가 유지되는가",
        "화재진압 장비와 소화기를 비치했는가"
      ),
      group(
        "공정 및 일정 관리",
        "일일 작업량과 공종별 누적 진척률이 보고자료와 일치하는가",
        "일정 지연 또는 미시공 구간이 있는가",
        "지연 시 보완계획과 추가 인력·장비 계획을 제출했는가",
        "작업량 증감과 공종 변경이 공정표와 내역서에 반영되었는가"
      )
    ];
  }
  if (step === "설계변경") {
    return [
      group(
        "설계변경 요인",
        "지형, 경사, 암반, 수종, 밀도, 경급이 설계와 다른가",
        "보호종, 습지, 산불취약지, 주민민원, 안전위험구역이 새로 발견되었는가",
        "공종, 작업량, 산물처리 방식, 집재·운반 공법 변경이 필요한가",
        "현장사진, GPS, 도면 비교, GIS 자료, 민원·협의 기록을 확보했는가"
      ),
      operationDesignChangeGroup(operation)
    ];
  }
  return [
    group(
      "최종 검수 및 성과평가",
      "감리일지, 감리보고서, 작업 전·후 사진, GPS 기록, 산물처리 기록이 완결되었는가",
      "공종별 종합품질을 우수·양호·보통·미흡 등급으로 평가했는가",
      "안전관리 수준, 일정 준수율, 예산 집행 효율성을 평가했는가",
      "시정·개선 필요 구간과 차기 연도 반영사항을 제안했는가"
    ),
    operationQualityGroup(operation)
  ];
}

function contextGroups(operation, step) {
  const groups = [];
  if (/계획|대상지|착수/.test(step)) {
    groups.push(operationPlanGroup(operation));
  }
  if (/설계|기초자료|수량|계약/.test(step)) {
    groups.push(operationDesignGroup(operation));
  }
  if (/작업|현장|품질|준공|완료|최종|공종/.test(step)) {
    groups.push(operationExecutionGroup(operation), operationQualityGroup(operation));
  }
  if (/산물|환경/.test(step)) {
    groups.push(operationMaterialGroup(operation));
  }
  return dedupeGroups(groups);
}

function dedupeGroups(groups) {
  const seen = new Set();
  return groups.filter((entry) => {
    if (!entry || seen.has(entry.title)) {
      return false;
    }
    seen.add(entry.title);
    return true;
  });
}

function operationPlanGroup(operation) {
  const common = {
    "조림사업": ["조림 적지, 수종, 묘목 수급, 식재시기를 사전에 검토했는가", "기계조림과 인력조림 가능 경사를 구분했는가", "계류부·보호구역·암반지 등 제외구역을 반영했는가"],
    "풀베기": ["조림목 활착 상태와 피해목 현황을 확인했는가", "풀베기 시기와 반복관리 주기가 현장 생육상태에 맞는가", "중심목 보호와 피해 예방 기준을 사전 공유했는가"],
    "덩굴제거": ["덩굴 피복률, 뿌리 분포, 조림목 감김 피해를 조사했는가", "절단·뿌리제거·약제처리 필요성을 구분했는가", "재발 가능 구간을 별도로 표시했는가"],
    "어린나무가꾸기": ["조림목 수고, 경합목, 불량목, 덩굴류를 조사했는가", "잔존본수 기준과 제거대상목 기준을 정했는가", "가지치기·덩굴제거 복합 공정 필요성을 검토했는가"],
    "가지치기": ["대상목 선정 기준과 절단높이를 정했는가", "고소작업·경사지 작업 위험구간을 확인했는가", "절단면 손상 방지와 산물정리 기준을 공유했는가"],
    "솎아베기": ["임분밀도, 경급분포, 수형, 제거 대상목 기준을 조사했는가", "간벌강도와 잔존목 보호 기준을 정했는가", "집재·운반로와 산물처리 방식을 사전 검토했는가"],
    "천연림보육": ["미래목 분포와 경합목 제거 기준을 정했는가", "혼효림 구조와 하층 유용수종 보존 여부를 검토했는가", "미래목 표시와 가지치기 필요성을 확인했는가"],
    "천연림개량": ["불량목 기준과 잔존 유용수종 보존 기준을 정했는가", "천연갱신 유도를 위한 광환경 확보 여부를 검토했는가", "벌채강도와 토양 훼손 위험을 검토했는가"],
    "산불예방 숲가꾸기": ["산불취약등급, 지표연료, 하층식생, 수관하단 높이를 확인했는가", "연료연속성 차단 구간과 산물반출 필요성을 검토했는가", "산불조심기간 작업 제한과 안전기준을 반영했는가"],
    "공익림기능증진": ["경관, 휴양, 수질보전, 재해저감 등 기능 목표를 정했는가", "생활권·하천·경사도·보호림 제한요인을 확인했는가", "최소개입 원칙과 민원 대응계획을 검토했는가"]
  };
  return group("작업종 계획", ...(common[operation] || common["공익림기능증진"]));
}

function operationDesignGroup(operation) {
  const common = {
    "조림사업": ["수종별 적지 기준, 표고, 방위, 토양조건과 수종 적합성을 확인했는가", "ha당 식재 본수, 식재 간격, 식혈 규격, 식재 시기를 명기했는가", "묘목 규격, 수량, 공급처와 검사증 확인 절차를 반영했는가"],
    "풀베기": ["잡초·관목 피도와 높이를 반영했는가", "전면·줄·부분베기 구분과 기계·인력 병행 기준을 정했는가", "조림목 피해 방지와 잔재물 처리 기준을 설계에 반영했는가"],
    "덩굴제거": ["덩굴 밀도와 조림목 피압 상태를 반영했는가", "뿌리제거, 약제처리, 지상부 제거 방식을 구분했는가", "접근장애구간과 재확산 방지 기준을 반영했는가"],
    "어린나무가꾸기": ["우량목·불량목 기준과 제거율을 반영했는가", "잔존본수, 간격, 수형개선 기준을 설계에 명확히 적었는가", "복합 공정과 산물처리 방식을 분리했는가"],
    "가지치기": ["대상목 수량과 작업높이를 명확히 산정했는가", "절단각도, 목리손상 방지, 절단면 품질 기준을 반영했는가", "고소·급경사지 작업 안전 기준을 설계에 포함했는가"],
    "솎아베기": ["간벌률, 제거본수, 경급, 재적 산출근거를 명시했는가", "미래목·제거대상목 표시 기준과 벌도방향을 반영했는가", "집재로, 운반로, 집재장 위치를 도면에 반영했는가"],
    "천연림보육": ["미래목 본수, 수종, 형질, 배치 기준을 반영했는가", "경합목 제거 범위와 하층 보호목 보존 기준을 명시했는가", "혼효림 구조와 생물다양성 보전 기준을 반영했는가"],
    "천연림개량": ["개량 대상지 사유와 불량목 기준을 명확히 했는가", "후계림 조성과 천연갱신 유도 기준을 반영했는가", "벌채강도와 잔존목 보호 기준을 설계에 포함했는가"],
    "산불예방 숲가꾸기": ["연료연속성 차단과 수관하단 높이 확보 기준을 반영했는가", "산불취약구역 우선순위와 완충구역을 도면화했는가", "위험 산물 전량수집 또는 반출 기준을 반영했는가"],
    "공익림기능증진": ["기능별 목표와 작업강도를 설계도서에 명확히 표시했는가", "생활권·경관·하천 영향 최소화 기준을 반영했는가", "보호림, 수원함양림, 경관림 기능 훼손 방지 기준을 포함했는가"]
  };
  return group("작업종 설계 기준", ...(common[operation] || common["공익림기능증진"]));
}

function operationExecutionGroup(operation) {
  const common = {
    "조림사업": ["식재구덩이 규격과 식재 깊이를 준수했는가", "묘목 뿌리 건조·꺾임·말림 없이 식재했는가", "답압, 지주목, 보호대, 멀칭 등 보조조치를 기준에 맞게 시공했는가"],
    "풀베기": ["절단높이 5~10cm 기준을 준수했는가", "중심목과 어린나무를 손상하지 않았는가", "미작업 구간과 작업 편차가 없는가"],
    "덩굴제거": ["덩굴 줄기를 적정 위치에서 절단하고 상부 걸림을 제거했는가", "뿌리·지하경 제거 또는 재발방지 처리가 되었는가", "주요 수목의 수관과 줄기 손상이 없는가"],
    "어린나무가꾸기": ["경합목, 불량목, 고사목 제거 기준을 준수했는가", "잔존목 수형과 간격이 균형적으로 유지되는가", "잔존목 줄기와 가지 손상이 없는가"],
    "가지치기": ["절단높이와 절단각도가 기준에 맞는가", "목리손상, 껍질 찢김, 균열이 없는가", "대상 외 나무를 작업하지 않았는가"],
    "솎아베기": ["간벌률과 제거대상목 기준을 준수했는가", "벌도 방향이 잔존목 보호에 적정한가", "체인톱 절단면, 절단높이, 안전거리를 확인했는가"],
    "천연림보육": ["미래목 중심으로 경합목을 제거했는가", "보호목과 하층 유용수종이 보존되었는가", "작업 후 생태계 교란과 산물 방치가 없는가"],
    "천연림개량": ["불량목 제거와 유용수종 보존이 기준에 맞는가", "후계림 조성을 위한 광환경이 확보되었는가", "벌채강도가 과도하지 않은가"],
    "산불예방 숲가꾸기": ["하층식생 정리와 수관하단 높이 확보가 이행되었는가", "연료연속성 차단 구간 품질이 확보되었는가", "산불위험 산물을 우선 정리했는가"],
    "공익림기능증진": ["하층식생을 과도하게 제거하지 않았는가", "경관, 휴양, 수질보전 목적에 맞게 작업했는가", "생활권 민원과 통행 안전을 관리했는가"]
  };
  return group("작업 실행 기준", ...(common[operation] || common["공익림기능증진"]));
}

function operationQualityGroup(operation) {
  const common = {
    "조림사업": ["실측 식재 면적과 식재 본수가 설계 기준과 허용오차 내에 있는가", "묘목 활착 상태, 고사목, 병해충 감염, 뿌리 건조·손상 여부를 확인했는가", "준공 후 활착률 미달 구역의 보완계획이 정리되었는가"],
    "풀베기": ["중심목 피해와 미작업 구간이 없는가", "경사구간에서도 작업 품질을 유지했는가", "피해목, 고사목, 생존목 조사가 필요한 구간을 확인했는가"],
    "덩굴제거": ["덩굴 재발 가능 구간과 미정리 구간이 없는가", "양호·불량 구분과 보완작업 지시가 가능한가", "과도한 하층식생 제거가 없는가"],
    "어린나무가꾸기": ["잔존본수 기준을 충족했는가", "제거목 기준이 경합목, 비생장목, 고사목 기준과 맞는가", "임분의 균형적 구조가 유지되는가"],
    "가지치기": ["절단면이 균일하고 수간 손상이 없는가", "과도한 가지 제거로 생육저해가 발생하지 않는가", "고소작업 구간의 안전과 품질이 확보되었는가"],
    "솎아베기": ["제거본수, 경급, 재적 등 산출근거가 타당한가", "집재·운반 시 잔존목과 토양 훼손이 최소화되었는가", "집재로 주변 정리와 흔적 최소화가 되었는가"],
    "천연림보육": ["미래목 선정과 분포가 적정한가", "미래목 생장 경합목 제거가 적정한가", "혼효림 구조와 생물다양성이 유지되는가"],
    "천연림개량": ["개량 목적과 잔존 수종 구성이 일치하는가", "토양 훼손과 잔존목 손상을 최소화했는가", "개량 후 관리 필요 구간을 표시했는가"],
    "산불예방 숲가꾸기": ["연료축적 감소 상태가 확인되는가", "위험구역 산물이 수집·반출 또는 적정 처리되었는가", "산불취약구역 우선 작업이 확인되는가"],
    "공익림기능증진": ["기능 목표 달성 정도가 확인되는가", "하층식생과 자생식생 훼손을 최소화했는가", "주민 민원과 생태 영향 보완사항을 기록했는가"]
  };
  return group("작업 품질 기준", ...(common[operation] || common["공익림기능증진"]));
}

function operationMaterialGroup(operation) {
  const common = {
    "조림사업": ["식재 전 장애물과 잔재물 정리 범위가 설계와 일치하는가", "식재 작업 중 발생한 포장재, 비닐, 보호자재 잔재가 방치되지 않았는가", "작업로, 묘목 반입경로, 통행로가 원상 복구되었는가"],
    "풀베기": ["풀, 덩굴, 잎, 잡초류는 임지 내 잔존 원칙을 적용했는가", "조림목 피해 방지를 위해 필요한 부분만 제거했는가", "산물 방치가 산불위험이나 생장장애를 높이지 않는가"],
    "덩굴제거": ["덩굴, 줄기, 폐목을 식생 피해가 없도록 집적했는가", "현장 매립을 금지하고 모아 정리했는가", "덩굴 재발을 유발하는 잔존부가 없는가"],
    "어린나무가꾸기": ["불량목과 가지를 등고선 방향과 경사도를 고려해 정리했는가", "집적 금지 또는 제한 기준을 준수했는가", "잔존목 생장과 현장 통행에 지장이 없도록 정리했는가"],
    "가지치기": ["절단 가지가 잔존목 생장과 통행을 방해하지 않도록 정리되었는가", "생활권, 등산로, 도로 주변 가지 방치가 없는가", "병해충 또는 산불위험 산물의 별도 처리를 검토했는가"],
    "솎아베기": ["벌채목과 가지 방치가 없는가", "집재, 파쇄, 반출 기준을 준수했는가", "하천, 습지, 도로 유입 위험 구간을 정리했는가"],
    "산불예방 숲가꾸기": ["산불방지대와 작업로 주변 산물을 집중 정리했는가", "위험구역 산물을 전량 수집했는가", "연료축적을 증가시키는 잔재물 방치가 없는가"],
    "공익림기능증진": ["가지와 벌채목을 등고선 방향으로 정리했는가", "주요 통로, 생활권, 경관·환경 영향을 고려했는가", "경관 영향이 최소화되도록 정리했는가"]
  };
  return group("산물·현장정리", ...(common[operation] || common["공익림기능증진"]));
}

function operationDesignChangeGroup(operation) {
  return group(
    "작업종 설계변경 검토",
    `${operation} 작업목적과 현장 조건이 설계와 달라졌는가`,
    "공종 범위, 작업강도, 산물처리 방식 변경이 필요한가",
    "보호종, 습지, 생활권 민원 등 신규 제한요인이 발견되었는가",
    "변경 후 품질, 안전, 환경, 예산 영향이 재검토되었는가"
  );
}

function standardPlotGroup(operation) {
  if (operation === "풀베기") {
    return group("표준지 조사 - 풀베기", "설계표준지 조사비율은 사업면적의 1% 이상인가", "감리표준지 조사비율은 사업면적의 2% 이상인가", "표준지 크기는 200㎡ 원칙을 적용했는가", "조림수종, 조림목 본수, 고사목 본수, 피해목 본수, 제거식생을 조사했는가");
  }
  if (operation === "덩굴제거") {
    return group("표준지 조사 - 덩굴제거", "설계표준지 조사비율은 사업면적의 0.5%인가", "본수조사는 50㎡, 피복도조사는 100㎡ 기준을 적용했는가", "감리표준지 조사비율은 사업면적의 1% 이상인가", "GPS 좌표, 칡덩굴 본수, 피복도, 경사도와 장애물을 기록했는가");
  }
  if (operation === "어린나무가꾸기") {
    return group("표준지 조사 - 어린나무가꾸기", "설계표준지 조사비율은 사업면적의 0.5%인가", "표준지 크기는 100㎡ 기준을 적용했는가", "조림목 본수, 흉고직경, 수고, 가지치기 본수, 제거대상목을 조사했는가", "보완작업 지시 필요 구간을 기록했는가");
  }
  if (operation === "솎아베기") {
    return group("표준지 조사 - 솎아베기", "설계표준지 조사비율은 사업면적의 1% 이상인가", "감리표준지 조사비율은 사업면적의 0.5% 이상인가", "DBH 6cm 이상 교목을 2cm 괄약으로 측정했는가", "수고, 입목축적, 간벌률, 제거대상목, 미래목 표시를 기록했는가");
  }
  return null;
}

function selectionGroup(operation) {
  if (!["솎아베기", "천연림보육", "천연림개량"].includes(operation)) {
    return null;
  }
  return group(
    "선목",
    "미래목은 피압받지 않은 상층 우세목이며 폭목은 제외했는가",
    "미래목은 줄기가 곧고 병해충·물리적 피해가 없는가",
    "미래목 간 거리는 최소 5m 이상이고 임지 내 고르게 분포하는가",
    "제거대상목은 미래목 생장을 억압하거나 수관·줄기에 피해를 주는 나무로 한정했는가"
  );
}

function pruningGroup(operation) {
  if (!["어린나무가꾸기", "솎아베기", "천연림보육"].includes(operation)) {
    return null;
  }
  return group(
    "가지치기 세부 공정",
    "가지치기 대상 미래목 또는 우량목이 명확히 구분되어 있는가",
    "가지치기는 미래목 중심으로 실시하고 불필요한 대상목을 제외했는가",
    "톱을 사용해 절단면을 균일하게 처리했는가",
    "과도한 가지 제거로 생육저해가 발생하지 않는가"
  );
}

function render() {
  if (state.screen === "operation") {
    renderOperation();
  } else if (state.screen === "checklist") {
    renderChecklist();
  } else if (state.screen === "saved") {
    renderSaved();
  } else {
    renderRole();
  }
}

function shell(title, subtitle, body) {
  app.innerHTML = `
    <main class="screen">
      <header class="topbar">
        <div>
          <h1 class="title">${escapeHtml(title)}</h1>
          <p class="subtitle">${escapeHtml(subtitle || "")}</p>
        </div>
        <button class="home-button" data-action="home" type="button">처음</button>
      </header>
      ${body}
    </main>
  `;
}

function renderRole() {
  const buttons = ROLES.map((role) => `<button class="choice-button" data-action="choose-role" data-role="${escapeAttr(role)}" type="button">${escapeHtml(role)}</button>`).join("");
  shell(
    "역할 선택",
    "숲가꾸기 품질관리 체크리스트",
    `<section class="section stack">${buttons}</section>
     <section class="section">
       <button class="choice-button" data-action="saved" type="button">저장 목록</button>
     </section>`
  );
}

function renderOperation() {
  const buttons = OPERATIONS.map((operation) => `<button class="choice-button" data-action="choose-operation" data-operation="${escapeAttr(operation)}" type="button">${escapeHtml(operation)}</button>`).join("");
  shell(
    "작업종 선택",
    state.role,
    `<button class="back-button" data-action="back-role" type="button">역할 다시 선택</button>
     <section class="section stack">${buttons}</section>`
  );
}

function renderChecklist() {
  loadDraft();
  const groups = buildChecklistGroups(state.role, state.operation);
  const meta = META_FIELDS.map(([key, label]) => `
    <div class="field ${key === "note" ? "full" : ""}">
      <label for="meta-${key}">${label}</label>
      ${key === "note"
        ? `<textarea id="meta-${key}" data-meta="${key}">${escapeHtml(draft.meta[key] || "")}</textarea>`
        : `<input id="meta-${key}" data-meta="${key}" value="${escapeAttr(draft.meta[key] || "")}">`}
    </div>
  `).join("");
  const groupHtml = groups.map((entry, groupIndex) => `
    <details class="group" ${groupIndex === 0 ? "open" : ""}>
      <summary>${escapeHtml(entry.title)}</summary>
      <div class="items">
        ${entry.items.map((item, itemIndex) => renderItem(entry.title, item, itemIndex)).join("")}
      </div>
    </details>
  `).join("");

  shell(
    state.operation,
    `${state.role} / ${STEP_ALL}`,
    `<button class="back-button" data-action="back-operation" type="button">작업종 다시 선택</button>
     <section class="section">
       <h2 class="section-title">현장 정보</h2>
       <div class="meta-grid">${meta}</div>
     </section>
     <section class="progress-box">
       <div class="progress-track"><div class="progress-fill" id="progress-fill"></div></div>
       <div class="progress-text" id="progress-text"></div>
     </section>
     <section class="section stack">${groupHtml}</section>
     <section class="section">
       <button class="primary-button" data-action="save" type="button">저장</button>
     </section>`
  );
  updateProgress();
}

function renderItem(groupTitle, itemText, itemIndex) {
  const key = answerKey(groupTitle, itemIndex);
  const answer = draft.answers[key] || { status: "", memo: "" };
  const status = STATUS.map((entry) => `
    <label class="status-choice">
      <input type="radio" name="${escapeAttr(key)}" data-answer-status="${escapeAttr(key)}" value="${escapeAttr(entry)}" ${answer.status === entry ? "checked" : ""}>
      <span>${escapeHtml(entry)}</span>
    </label>
  `).join("");
  return `
    <article class="item">
      <p class="item-text">${itemIndex + 1}. ${escapeHtml(itemText)}</p>
      <div class="status-grid">${status}</div>
      <textarea class="memo" data-answer-memo="${escapeAttr(key)}" placeholder="메모">${escapeHtml(answer.memo || "")}</textarea>
    </article>
  `;
}

function renderSaved() {
  const records = sortedSaved();
  const list = records.length
    ? records.map((record) => `
      <div class="saved-row">
        <input type="checkbox" data-saved-check="${escapeAttr(record.id)}">
        <div>
          <p class="saved-name">${escapeHtml(record.name)}</p>
          <p class="saved-meta">${escapeHtml(formatDate(record.createdAt))} / ${escapeHtml(record.role)} / ${escapeHtml(record.operation)}</p>
        </div>
        <button class="small-button" data-action="open-saved" data-id="${escapeAttr(record.id)}" type="button">열기</button>
      </div>
    `).join("")
    : `<div class="empty">저장된 점검파일이 없습니다.</div>`;
  shell(
    "저장 목록",
    "저장한 점검파일",
    `<button class="back-button" data-action="back-role" type="button">역할 선택으로 돌아가기</button>
     <section class="section stack">
       <label class="control-label" for="sort">정렬</label>
       <select class="sort-select" id="sort" data-action="sort">
         <option value="created" ${state.sort === "created" ? "selected" : ""}>생성일자순</option>
         <option value="name" ${state.sort === "name" ? "selected" : ""}>이름순</option>
       </select>
       <label class="status-choice"><input type="checkbox" data-action="select-all"> 전체 선택</label>
       <div class="button-row">
         <button class="secondary-button" data-action="export-pdf" type="button">PDF 내보내기</button>
         <button class="danger-button" data-action="delete-selected" type="button">선택 삭제</button>
       </div>
     </section>
     <section class="section stack">${list}</section>`
  );
}

function answerKey(groupTitle, itemIndex) {
  return `${state.role}|${state.operation}|${STEP_ALL}|${groupTitle}|${itemIndex}`;
}

function draftKey() {
  return `${STORE_DRAFT_PREFIX}${state.role}|${state.operation}|${STEP_ALL}`;
}

function loadDraft() {
  const saved = localStorage.getItem(draftKey());
  draft = saved ? { ...emptyDraft(), ...JSON.parse(saved) } : emptyDraft();
  draft.meta = { ...emptyDraft().meta, ...(draft.meta || {}) };
  draft.answers = draft.answers || {};
}

function persistDraft() {
  if (!state.role || !state.operation) {
    return;
  }
  localStorage.setItem(draftKey(), JSON.stringify(draft));
}

function savedRecords() {
  try {
    return JSON.parse(localStorage.getItem(STORE_SAVED) || "[]");
  } catch {
    return [];
  }
}

function setSavedRecords(records) {
  localStorage.setItem(STORE_SAVED, JSON.stringify(records));
}

function sortedSaved() {
  const records = savedRecords();
  records.sort((a, b) => {
    if (state.sort === "name") {
      return a.name.localeCompare(b.name, "ko");
    }
    return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
  });
  return records;
}

function saveInspection() {
  const now = new Date();
  const nameParts = [
    draft.meta.location || "위치미기재",
    draft.meta.date || todayText(),
    draft.meta.project || "사업명미기재",
    state.role,
    state.operation,
    STEP_ALL,
    now.toTimeString().slice(0, 8).replaceAll(":", "")
  ];
  const record = {
    id: `${Date.now()}-${Math.random().toString(16).slice(2)}`,
    name: sanitizeName(nameParts.join("_")),
    createdAt: now.toISOString(),
    role: state.role,
    operation: state.operation,
    step: STEP_ALL,
    meta: { ...draft.meta },
    answers: { ...draft.answers }
  };
  const records = savedRecords();
  records.push(record);
  setSavedRecords(records);
  toast(`저장 완료: ${record.name}`);
}

function sanitizeName(text) {
  return text.replace(/[\\/:*?"<>|]/g, "_").replace(/\s+/g, "_").slice(0, 120);
}

function selectedIds() {
  return Array.from(document.querySelectorAll("[data-saved-check]:checked")).map((input) => input.dataset.savedCheck);
}

function selectedRecords() {
  const ids = new Set(selectedIds());
  return savedRecords().filter((record) => ids.has(record.id));
}

function deleteSelected() {
  const ids = new Set(selectedIds());
  if (ids.size === 0) {
    toast("삭제할 파일을 선택하세요.");
    return;
  }
  if (!confirm(`${ids.size}개 저장파일을 삭제할까요?`)) {
    return;
  }
  setSavedRecords(savedRecords().filter((record) => !ids.has(record.id)));
  toast(`${ids.size}개 파일을 삭제했습니다.`);
  renderSaved();
}

function exportPdf() {
  const records = selectedRecords();
  if (records.length === 0) {
    toast("PDF로 내보낼 파일을 선택하세요.");
    return;
  }
  const win = window.open("", "_blank");
  if (!win) {
    toast("인쇄 창을 열 수 없습니다.");
    return;
  }
  win.document.write(printHtml(records));
  win.document.close();
  setTimeout(() => win.print(), 300);
}

function printHtml(records) {
  const body = records.map((record) => {
    const groups = buildChecklistGroups(record.role, record.operation);
    return `
      <section class="report">
        <h1>${escapeHtml(record.name)}</h1>
        <table>
          <tbody>
            <tr><th>저장일</th><td>${escapeHtml(formatDate(record.createdAt))}</td></tr>
            <tr><th>역할</th><td>${escapeHtml(record.role)}</td></tr>
            <tr><th>작업종</th><td>${escapeHtml(record.operation)}</td></tr>
            <tr><th>점검범위</th><td>${escapeHtml(record.step)}</td></tr>
            ${META_FIELDS.map(([key, label]) => `<tr><th>${escapeHtml(label)}</th><td>${escapeHtml(record.meta?.[key] || "-")}</td></tr>`).join("")}
          </tbody>
        </table>
        ${groups.map((entry) => `
          <h2>${escapeHtml(entry.title)}</h2>
          ${entry.items.map((item, index) => {
            const key = `${record.role}|${record.operation}|${record.step}|${entry.title}|${index}`;
            const answer = record.answers?.[key] || {};
            return `<div class="item"><strong>${index + 1}. ${escapeHtml(item)}</strong><br>판정: ${escapeHtml(answer.status || "-")}${answer.memo ? `<br>메모: ${escapeHtml(answer.memo)}` : ""}</div>`;
          }).join("")}
        `).join("")}
      </section>`;
  }).join("");
  return `<!doctype html>
    <html lang="ko">
    <head>
      <meta charset="utf-8">
      <title>점검파일 내보내기</title>
      <style>
        body { font-family: -apple-system, BlinkMacSystemFont, "Apple SD Gothic Neo", sans-serif; color: #202720; line-height: 1.45; }
        .report { page-break-after: always; padding: 18px; }
        h1 { color: #1f472c; font-size: 22px; }
        h2 { color: #1f472c; font-size: 16px; margin-top: 22px; border-bottom: 1px solid #d7e2d3; padding-bottom: 4px; }
        table { border-collapse: collapse; width: 100%; margin: 12px 0 18px; }
        th, td { border: 1px solid #d7e2d3; padding: 7px 8px; text-align: left; vertical-align: top; }
        th { width: 110px; background: #e6efe2; }
        .item { margin: 9px 0; break-inside: avoid; }
      </style>
    </head>
    <body>${body}</body>
    </html>`;
}

function openSaved(id) {
  const record = savedRecords().find((entry) => entry.id === id);
  if (!record) {
    toast("저장파일을 찾을 수 없습니다.");
    return;
  }
  state = {
    ...state,
    screen: "checklist",
    role: record.role,
    operation: record.operation,
    step: STEP_ALL
  };
  draft = {
    meta: { ...emptyDraft().meta, ...(record.meta || {}) },
    answers: { ...(record.answers || {}) }
  };
  persistDraft();
  renderChecklist();
  toast("불러오기 완료");
}

function updateProgress() {
  const groups = buildChecklistGroups(state.role, state.operation);
  const total = groups.reduce((sum, entry) => sum + entry.items.length, 0);
  const done = Object.values(draft.answers).filter((answer) => answer.status).length;
  const percent = total ? Math.round((done / total) * 100) : 0;
  const fill = document.getElementById("progress-fill");
  const text = document.getElementById("progress-text");
  if (fill) {
    fill.style.width = `${percent}%`;
  }
  if (text) {
    text.textContent = `${done}/${total} 항목 완료 (${percent}%)`;
  }
}

function toast(message) {
  const existing = document.querySelector(".toast");
  if (existing) {
    existing.remove();
  }
  const node = document.createElement("div");
  node.className = "toast";
  node.textContent = message;
  document.body.appendChild(node);
  setTimeout(() => node.remove(), 2200);
}

function formatDate(value) {
  if (!value) {
    return "-";
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return date.toLocaleString("ko-KR", {
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit"
  });
}

function escapeHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#039;");
}

function escapeAttr(value) {
  return escapeHtml(value);
}

document.addEventListener("click", (event) => {
  const target = event.target.closest("[data-action]");
  if (!target) {
    return;
  }
  const action = target.dataset.action;
  if (action === "home" || action === "back-role") {
    state.screen = "role";
    renderRole();
  } else if (action === "choose-role") {
    state.role = target.dataset.role;
    state.screen = "operation";
    renderOperation();
  } else if (action === "back-operation") {
    state.screen = "operation";
    renderOperation();
  } else if (action === "choose-operation") {
    state.operation = target.dataset.operation;
    state.step = STEP_ALL;
    state.screen = "checklist";
    renderChecklist();
  } else if (action === "saved") {
    state.screen = "saved";
    renderSaved();
  } else if (action === "save") {
    persistDraft();
    saveInspection();
  } else if (action === "select-all") {
    document.querySelectorAll("[data-saved-check]").forEach((input) => {
      input.checked = target.checked;
    });
  } else if (action === "delete-selected") {
    deleteSelected();
  } else if (action === "export-pdf") {
    exportPdf();
  } else if (action === "open-saved") {
    openSaved(target.dataset.id);
  }
});

document.addEventListener("change", (event) => {
  if (event.target.matches("[data-answer-status]")) {
    const key = event.target.dataset.answerStatus;
    draft.answers[key] = { ...(draft.answers[key] || {}), status: event.target.value };
    persistDraft();
    updateProgress();
  }
  if (event.target.matches("[data-action='sort']")) {
    state.sort = event.target.value;
    renderSaved();
  }
});

document.addEventListener("input", (event) => {
  if (event.target.matches("[data-meta]")) {
    draft.meta[event.target.dataset.meta] = event.target.value;
    persistDraft();
  }
  if (event.target.matches("[data-answer-memo]")) {
    const key = event.target.dataset.answerMemo;
    draft.answers[key] = { ...(draft.answers[key] || {}), memo: event.target.value };
    persistDraft();
  }
});

if ("serviceWorker" in navigator && location.protocol !== "file:") {
  navigator.serviceWorker.register("./service-worker.js").catch(() => {});
}

renderRole();
