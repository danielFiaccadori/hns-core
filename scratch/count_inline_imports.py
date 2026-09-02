import os
import re

SRC_DIR = r"c:\Users\Daniel\Desktop\Reams of Mineterra\HnS Core\src\main\java"
FQCN_REGEX = re.compile(r'\b((net\.minecraft|net\.neoforged)(?:\.[a-z0-9_]+)+\.([A-Z][a-zA-Z0-9_]*))\b')
IMPORT_REGEX = re.compile(r'^import\s+([a-zA-Z0-9_\.]+);', re.MULTILINE)

def process_file(filepath):
    with open(filepath, 'r', encoding='utf-8') as f:
        content = f.read()
    
    existing_imports = set(match.group(1) for match in IMPORT_REGEX.finditer(content))
    simple_names_in_file = {imp.split('.')[-1]: imp for imp in existing_imports}
    
    lines = content.split('\n')
    found_count = 0
    collisions = 0
    
    for line in lines:
        stripped = line.lstrip()
        if stripped.startswith('import ') or stripped.startswith('package '):
            continue
            
        parts = re.split(r'("(?:\\.|[^"\\])*")', line)
        for i, part in enumerate(parts):
            if i % 2 == 0:
                for match in FQCN_REGEX.finditer(part):
                    fqcn = match.group(1)
                    simple_name = match.group(3)
                    
                    if simple_name in simple_names_in_file:
                        if simple_names_in_file[simple_name] != fqcn:
                            collisions += 1
                            continue # Cannot refactor due to collision
                    
                    simple_names_in_file[simple_name] = fqcn
                    found_count += 1
                    
    return found_count, collisions

def main():
    total_imports = 0
    total_collisions = 0
    files_affected = 0
    
    for root, dirs, files in os.walk(SRC_DIR):
        for file in files:
            if file.endswith('.java'):
                count, collisions = process_file(os.path.join(root, file))
                total_imports += count
                total_collisions += collisions
                if count > 0:
                    files_affected += 1
                    
    print(f"Found {total_imports} inline imports across {files_affected} files.")
    if total_collisions > 0:
        print(f"Warning: {total_collisions} collisions detected (same simple name, different package).")

if __name__ == '__main__':
    main()
