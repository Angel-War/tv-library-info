class AppItem {
  final String id;
  final String title;
  final String subtitle;

  const AppItem({
    required this.id,
    required this.title,
    this.subtitle = '',
  });

  Map<String, dynamic> toJson() => {
        'id': id,
        'title': title,
        'subtitle': subtitle,
      };

  factory AppItem.fromJson(Map<String, dynamic> j) => AppItem(
        id: (j['id'] ?? '').toString(),
        title: (j['title'] ?? '').toString(),
        subtitle: (j['subtitle'] ?? '').toString(),
      );
}
