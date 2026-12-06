import 'package:flutter/material.dart';

class OrderSummaryScreen extends StatelessWidget {
  final double subtotal;
  final int itemCount;
  final VoidCallback onConfirm;

  const OrderSummaryScreen({
    super.key,
    required this.subtotal,
    required this.itemCount,
    required this.onConfirm,
  });

  @override
  Widget build(BuildContext context) {
    const shipping = 45.0;
    final total = subtotal + shipping;
    return Scaffold(
      appBar: AppBar(title: const Text('ملخص وتأكيد الطلب')),
      body: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Card(
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Column(
                  children: [
                    _row('عدد المنتجات', '$itemCount'),
                    const Divider(),
                    _row('المجموع الفرعي', '${subtotal.toStringAsFixed(0)} ج.م'),
                    const SizedBox(height: 6),
                    _row('الشحن السريع', '${shipping.toStringAsFixed(0)} ج.م'),
                    const Divider(),
                    _row('الإجمالي النهائي', '${total.toStringAsFixed(0)} ج.م', bold: true),
                  ],
                ),
              ),
            ),
            const Spacer(),
            FilledButton.icon(
              onPressed: () {
                onConfirm();
                Navigator.of(context).pop();
              },
              icon: const Icon(Icons.check_circle_rounded),
              label: const Text('تأكيد وإرسال الطلب الآن'),
            ),
          ],
        ),
      ),
    );
  }

  Widget _row(String k, String v, {bool bold = false}) => Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(k, style: TextStyle(fontWeight: bold ? FontWeight.w900 : FontWeight.w500)),
          Text(v, style: TextStyle(fontWeight: bold ? FontWeight.w900 : FontWeight.w700)),
        ],
      );
}
