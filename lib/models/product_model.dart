class ProductItem {
  final String id;
  final String name;
  final String category;
  final double price;
  final double rating;
  final String description;
  final int iconCode;

  const ProductItem({
    required this.id,
    required this.name,
    required this.category,
    required this.price,
    this.rating = 4.8,
    required this.description,
    required this.iconCode,
  });

  Map<String, dynamic> toJson() => {
        'id': id,
        'name': name,
        'category': category,
        'price': price,
        'rating': rating,
        'description': description,
        'iconCode': iconCode,
      };
}
