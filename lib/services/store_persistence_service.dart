import 'dart:convert';
import 'package:shared_preferences/shared_preferences.dart';

class StorePersistenceService {
  static const _cartKey = 'store_cart_v1';
  static const _favKey = 'store_favs_v1';

  static Future<Map<String, int>> loadCart() async {
    final prefs = await SharedPreferences.getInstance();
    final raw = prefs.getString(_cartKey);
    if (raw == null) return <String, int>{};
    final decoded = jsonDecode(raw) as Map<String, dynamic>;
    return decoded.map((k, v) => MapEntry(k, (v as num).toInt()));
  }

  static Future<void> saveCart(Map<String, int> cart) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_cartKey, jsonEncode(cart));
  }

  static Future<Set<String>> loadFavorites() async {
    final prefs = await SharedPreferences.getInstance();
    return (prefs.getStringList(_favKey) ?? const <String>[]).toSet();
  }

  static Future<void> saveFavorites(Set<String> favs) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setStringList(_favKey, favs.toList());
  }
}
