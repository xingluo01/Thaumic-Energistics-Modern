---
navigation:
  title: 源質與奧術自動化
  position: 50
  parent: thaumicenergistics_ce:index.md
  icon: thaumicenergistics_ce:alchemy_provider
item_ids:
- thaumicenergistics_ce:alchemy_provider
- thaumicenergistics_ce:arcane_assembler
- thaumicenergistics_ce:knowledge_core
- thaumicenergistics_modern:arcane_encoding_terminal
---

# 源質與奧術自動化

先決定要由 ME 網路接手哪一步。

- [用 ME 匯流排輸送源質](thaumicenergistics_ce:essentia-buses.md)
- [自動化注魔](thaumicenergistics_ce:infusion-automation.md)
- [蒸餾樣板](thaumicenergistics_ce:distillation-patterns.md)

## 煉金

<ItemLink id="thaumicenergistics_ce:alchemy_provider" /> 會按相鄰相容設備的請求補充源質。配方改變時不必重新配置輸出過濾。若供料停滯，先去源質終端核對對應要素的庫存。

## 注魔觀測

<ItemLink id="thaumicenergistics_ce:occult_monitor" /> 只負責讀數。手持物品潛行右擊可開啟自動注魔：觀測器會記住你，等台座與源質齊備、且你在研究裡解鎖了該配方，它便代你啟動符文矩陣；缺的源質若網路裡有樣板，會先下單補齊再啟動。

## 奧術裝配

在 <ItemLink id="thaumicenergistics_modern:arcane_encoding_terminal" /> 上編碼配方：按奧術工作臺的擺法放好材料，確認產物預覽無誤後按下編碼按鈕，樣板就寫進知識核心。將核心放入 <ItemLink id="thaumicenergistics_ce:arcane_assembler" />，接好物品與 Vis 供應，再送出合成任務。

一次只跑一單不夠用時，<ItemLink id="thaumicenergistics_modern:extended_arcane_assembler" /> 能在同一個方塊裡並排跑八單，見[拓展奧術裝配室](thaumicenergistics_ce:extended-arcane-assembler.md)。


## 靈氣

- [靈氣存儲](thaumicenergistics_ce:vis-storage.md)：把環境靈氣收進網絡，當成一份可支取的庫存。
- [靈氣與光環部件](thaumicenergistics_ce:vis-aura.md)：在區塊與網絡之間搬運靈氣，並把元始折回靈氣。
