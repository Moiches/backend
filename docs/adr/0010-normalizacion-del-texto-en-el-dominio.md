# El texto buscable se normaliza en el dominio, no con analizadores del índice

Antes de indexar, una función pura del dominio normaliza cada texto buscable: minúsculas, sin acentos, sin apóstrofos ni ´, los demás signos como espacio y los espacios repetidos como uno. La consulta pasa por la misma función. Cada texto guarda dos campos derivados: el normalizado, para autocompletar por palabra y para fuzzy, y uno compacto sin espacios guardado entero, que es coincidencia exacta si es igual a la consulta compacta y de prefijo si empieza con ella. Con el analizador estándar fallarían casos reales: «levis» no encuentra «Pantalón Levi´s», porque el ´ parte la palabra, y «playstation» no encuentra «Play Station 5». En Java, estas reglas se prueban sin Docker y sobreviven a un cambio de motor de búsqueda.

## Opciones consideradas

- Analizadores personalizados en la definición del índice (mapeo de caracteres, shingles): dejan las reglas fuera del código probado y engordan una definición que en Atlas Free no puede pasar de 3 KB.
- Indexar el texto compacto con `nGram`, como se planeó al principio: encuentra la consulta en cualquier parte del texto y no solo al inicio (`elda` encontraría «Zelda: Breathe of the Wild»), y llena el índice de fragmentos. Guardado entero, el mismo campo sirve para la coincidencia exacta y, con `wildcard`, para la de prefijo.

## Consecuencias

- Cambiar la normalización obliga a reconstruir la proyección de búsqueda.
