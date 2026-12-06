import 'package:flutter/material.dart';
import 'models/product_model.dart';

void main() => runApp(const ProStoreApp());

class ProStoreApp extends StatelessWidget {
  const ProStoreApp({super.key});

  @override
  Widget build(BuildContext context) {
    const accent = Color(0xFFFF6B00);
    return MaterialApp(
      debugShowCheckedModeBanner: false,
      title: 'متجر إلكتروني متكامل',
      theme: ThemeData(
        useMaterial3: true,
        brightness: Brightness.dark,
        scaffoldBackgroundColor: const Color(0xFF0E1015),
        colorScheme: ColorScheme.fromSeed(
          seedColor: accent,
          brightness: Brightness.dark,
        ),
      ),
      home: const Directionality(
        textDirection: TextDirection.rtl,
        child: StoreHomeScreen(),
      ),
    );
  }
}

class StoreHomeScreen extends StatefulWidget {
  const StoreHomeScreen({super.key});

  @override
  State<StoreHomeScreen> createState() => _StoreHomeScreenState();
}

class _StoreHomeScreenState extends State<StoreHomeScreen> {
  int _tab = 0;
  String _selectedCat = 'الكل';
  String _query = '';
  final Set<String> _favorites = <String>{};
  final Map<String, int> _cart = <String, int>{};

  static const _categories = ['الكل', 'إلكترونيات', 'ساعات', 'إكسسوارات'];
  static const _products = <ProductItem>[
    ProductItem(
      id: 'p1',
      name: 'سماعة Pro ANC اللاسلكية',
      category: 'إلكترونيات',
      price: 1450,
      description: 'عزل ضوضاء احترافي وبطارية حتى 40 ساعة',
      iconCode: 0,
    ),
    ProductItem(
      id: 'p2',
      name: 'ساعة Ultra Fit الذكية',
      category: 'ساعات',
      price: 2290,
      description: 'شاشة AMOLED وتتبع صحي ومقاومة للماء',
      iconCode: 1,
    ),
    ProductItem(
      id: 'p3',
      name: 'لوحة مفاتيح ميكانيكية',
      category: 'إلكترونيات',
      price: 1850,
      description: 'إضاءة هادئة واستجابة فائقة للبرمجة',
      iconCode: 2,
    ),
    ProductItem(
      id: 'p4',
      name: 'حقيبة لابتوب مضادة للماء',
      category: 'إكسسوارات',
      price: 780,
      description: 'تصميم عملي مبطن لحماية كاملة',
      iconCode: 3,
    ),
  ];

  IconData _productIcon(int idx) {
    switch (idx) {
      case 0:
        return Icons.headphones_rounded;
      case 1:
        return Icons.watch_rounded;
      case 2:
        return Icons.keyboard_rounded;
      default:
        return Icons.work_outline_rounded;
    }
  }

  double get _cartTotal {
    double sum = 0;
    for (final e in _cart.entries) {
      final prod = _products.firstWhere((p) => p.id == e.key);
      sum += prod.price * e.value;
    }
    return sum;
  }

  int get _cartCount => _cart.values.fold(0, (a, b) => a + b);

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    final filtered = _products.where((p) {
      final catOk = _selectedCat == 'الكل' || p.category == _selectedCat;
      final qOk = _query.isEmpty || p.name.contains(_query);
      return catOk && qOk;
    }).toList();

    return Scaffold(
      appBar: AppBar(
        title: const Text('متجر إلكتروني متكامل', style: TextStyle(fontWeight: FontWeight.w800)),
        actions: [
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 12),
            child: Chip(
              avatar: const Icon(Icons.shopping_cart_rounded, size: 16),
              label: Text('$_cartCount'),
            ),
          ),
        ],
      ),
      body: _tab == 0
          ? ListView(
              padding: const EdgeInsets.all(16),
              children: [
                TextField(
                  decoration: InputDecoration(
                    hintText: 'ابحث عن منتج...',
                    prefixIcon: const Icon(Icons.search_rounded),
                    filled: true,
                    fillColor: const Color(0xFF171A21),
                    border: OutlineInputBorder(
                      borderRadius: BorderRadius.circular(14),
                      borderSide: BorderSide.none,
                    ),
                  ),
                  onChanged: (v) => setState(() => _query = v.trim()),
                ),
                const SizedBox(height: 12),
                SizedBox(
                  height: 40,
                  child: ListView.separated(
                    scrollDirection: Axis.horizontal,
                    itemCount: _categories.length,
                    separatorBuilder: (_, __) => const SizedBox(width: 8),
                    itemBuilder: (_, i) {
                      final cat = _categories[i];
                      return ChoiceChip(
                        label: Text(cat),
                        selected: _selectedCat == cat,
                        onSelected: (_) => setState(() => _selectedCat = cat),
                      );
                    },
                  ),
                ),
                const SizedBox(height: 14),
                ...filtered.map((item) {
                  final fav = _favorites.contains(item.id);
                  final qty = _cart[item.id] ?? 0;
                  return Card(
                    color: const Color(0xFF171A21),
                    margin: const EdgeInsets.only(bottom: 10),
                    child: ListTile(
                      contentPadding: const EdgeInsets.all(12),
                      leading: CircleAvatar(
                        backgroundColor: cs.primary.withValues(alpha: 0.16),
                        child: Icon(_productIcon(item.iconCode), color: cs.primary),
                      ),
                      title: Text(item.name, style: const TextStyle(fontWeight: FontWeight.w800)),
                      subtitle: Text('${item.description}\n${item.price.toStringAsFixed(0)} ج.م'),
                      isThreeLine: true,
                      trailing: Column(
                        mainAxisAlignment: MainAxisAlignment.center,
                        children: [
                          InkWell(
                            onTap: () => setState(() {
                              if (fav) {
                                _favorites.remove(item.id);
                              } else {
                                _favorites.add(item.id);
                              }
                            }),
                            child: Icon(
                              fav ? Icons.favorite_rounded : Icons.favorite_border_rounded,
                              color: fav ? Colors.redAccent : null,
                              size: 20,
                            ),
                          ),
                          const SizedBox(height: 6),
                          InkWell(
                            onTap: () => setState(() => _cart[item.id] = qty + 1),
                            child: Icon(Icons.add_shopping_cart_rounded, color: cs.primary, size: 20),
                          ),
                        ],
                      ),
                    ),
                  );
                }),
              ],
            )
          : _tab == 1
              ? ListView(
                  padding: const EdgeInsets.all(16),
                  children: _favorites.isEmpty
                      ? const [Center(child: Padding(padding: EdgeInsets.all(32), child: Text('لا توجد منتجات في المفضلة بعد')))]
                      : _products
                          .where((p) => _favorites.contains(p.id))
                          .map((p) => Card(
                                color: const Color(0xFF171A21),
                                child: ListTile(
                                  title: Text(p.name),
                                  subtitle: Text('${p.price.toStringAsFixed(0)} ج.م'),
                                  trailing: FilledButton(
                                    onPressed: () => setState(() => _cart[p.id] = (_cart[p.id] ?? 0) + 1),
                                    child: const Text('أضف للسلة'),
                                  ),
                                ),
                              ))
                          .toList(),
                )
              : Padding(
                  padding: const EdgeInsets.all(16),
                  child: Column(
                    children: [
                      Expanded(
                        child: _cart.isEmpty
                            ? const Center(child: Text('سلة المشتريات فارغة'))
                            : ListView(
                                children: _cart.entries.map((e) {
                                  final prod = _products.firstWhere((p) => p.id == e.key);
                                  return Card(
                                    color: const Color(0xFF171A21),
                                    child: ListTile(
                                      title: Text(prod.name),
                                      subtitle: Text('${prod.price.toStringAsFixed(0)} × ${e.value}'),
                                      trailing: Row(
                                        mainAxisSize: MainAxisSize.min,
                                        children: [
                                          IconButton(
                                            icon: const Icon(Icons.remove_circle_outline),
                                            onPressed: () => setState(() {
                                              if (e.value <= 1) {
                                                _cart.remove(e.key);
                                              } else {
                                                _cart[e.key] = e.value - 1;
                                              }
                                            }),
                                          ),
                                          Text('${e.value}'),
                                          IconButton(
                                            icon: const Icon(Icons.add_circle_outline),
                                            onPressed: () => setState(() => _cart[e.key] = e.value + 1),
                                          ),
                                        ],
                                      ),
                                    ),
                                  );
                                }).toList(),
                              ),
                      ),
                      Card(
                        color: const Color(0xFF171A21),
                        child: Padding(
                          padding: const EdgeInsets.all(16),
                          child: Row(
                            children: [
                              Expanded(
                                child: Text(
                                  'الإجمالي: ${_cartTotal.toStringAsFixed(0)} ج.م',
                                  style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w900),
                                ),
                              ),
                              FilledButton(
                                onPressed: _cart.isEmpty
                                    ? null
                                    : () {
                                        setState(() => _cart.clear());
                                        ScaffoldMessenger.of(context).showSnackBar(
                                          const SnackBar(content: Text('تم تأكيد الطلب بنجاح!')),
                                        );
                                      },
                                child: const Text('تأكيد الطلب'),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _tab,
        onDestinationSelected: (i) => setState(() => _tab = i),
        destinations: const [
          NavigationDestination(icon: Icon(Icons.storefront_rounded), label: 'المتجر'),
          NavigationDestination(icon: Icon(Icons.favorite_rounded), label: 'المفضلة'),
          NavigationDestination(icon: Icon(Icons.shopping_cart_rounded), label: 'السلة'),
        ],
      ),
    );
  }
}
