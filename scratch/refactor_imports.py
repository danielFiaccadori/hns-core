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
    pkg_match = re.search(r'^package\s+[a-zA-Z0-9_\.]+;', content, re.MULTILINE)
    
    lines = content.split('\n')
    new_lines = []
    imports_to_add = set()
    changed = False
    
    for line in lines:
        stripped = line.lstrip()
        if stripped.startswith('import ') or stripped.startswith('package '):
            new_lines.append(line)
            continue
            
        parts = re.split(r'("(?:\\.|[^"\\])*")', line)
        new_parts = []
        for i, part in enumerate(parts):
            if i % 2 == 1:
                # String literal
                new_parts.append(part)
            else:
                def replacer(match):
                    fqcn = match.group(1)
                    simple_name = match.group(3)
                    
                    if simple_name in simple_names_in_file:
                        if simple_names_in_file[simple_name] != fqcn:
                            return fqcn # Collision
                    
                    imports_to_add.add(fqcn)
                    simple_names_in_file[simple_name] = fqcn
                    return simple_name
                
                new_part, count = FQCN_REGEX.subn(replacer, part)
                if count > 0:
                    changed = True
                new_parts.append(new_part)
        new_lines.append("".join(new_parts))
        
    if changed and imports_to_add:
        new_content = "\n".join(new_lines)
        
        imports_block = "\n".join(f"import {imp};" for imp in sorted(list(imports_to_add))) + "\n"
        
        last_import = None
        for m in IMPORT_REGEX.finditer(new_content):
            last_import = m
            
        if last_import:
            insert_pos = last_import.end()
            new_content = new_content[:insert_pos] + "\n" + imports_block.strip() + "\n" + new_content[insert_pos:]
        elif pkg_match:
            insert_pos = pkg_match.end()
            new_content = new_content[:insert_pos] + "\n\n" + imports_block.strip() + "\n" + new_content[insert_pos:]
        else:
            new_content = imports_block + "\n" + new_content
            
        # Clean up imports and remove duplicates
        final_lines = []
        seen_imports = set()
        for line in new_content.split('\n'):
            m = re.match(r'^import\s+([a-zA-Z0-9_\.]+);', line.strip())
            if m:
                if m.group(1) in seen_imports:
                    continue
                seen_imports.add(m.group(1))
            final_lines.append(line)
            
        final_content = "\n".join(final_lines)
        
        with open(filepath, 'w', encoding='utf-8') as f:
            f.write(final_content)
        print(f"Refactored {os.path.basename(filepath)}")

def main():
    for root, dirs, files in os.walk(SRC_DIR):
        for file in files:
            if file.endswith('.java'):
                process_file(os.path.join(root, file))
    print("Done!")

if __name__ == '__main__':
    main()
