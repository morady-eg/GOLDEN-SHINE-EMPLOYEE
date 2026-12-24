# قائمة الفحص قبل أي إصدار

بند إجباري، مش اختياري — أي إصدار بيعدّي على كل سطر هنا قبل ما يتبعت.

## خانات الكتابة (23 Dec 2026 — بعد كراش 216)
- [ ] كل شاشة فيها خانة كتابة اتفتحت واتكتب فيها: فاضي، رقم واحد، ٤ أرقام، ٦ أرقام، أرقام عربي (٠-٩)، مسح، ونص قصير.
- [ ] أي `TextField`/`BasicTextField` فيه `VisualTransformation`: الـ`OffsetMapping` بيرجّع قيم جوّه `0..الطول` في الاتجاهين، والـ`transformedToOriginal(طول المعروض)` = طول الأصل. الفحص الآلي: `ThousandsSeparatorTest` + `SourceHygieneTest.customVisualTransformationsAreAllowlisted`.
- [ ] كل تحويل جديد (فاصلة، قناع، أي حاجة) ليه اختبار وحدة على القيم: فاضي، ١، ١٢، ١٢٣، ١٠٠٠، ١٢٣٤٥٦.
- [ ] شاشة المصاريف بمبلغ ١٠٠٠ وأكتر: `FieldRenderTest.expenseOneThousand`.

## الإصدار نفسه
- [ ] `versionCode` أعلى من اللي على اللينك، و`versionName` متطابق مع `version.json`.
- [ ] APK موقّع بنفس الشهادة (`CN=Golden Shine Marble`).
- [ ] `sha256` للحجم اللي اتحمّل من اللينك مطابق لللي اتبنى.
- [ ] مفيش كراش في `logcat` بعد الدخول وتغيير الباسورد.
