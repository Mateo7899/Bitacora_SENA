from pathlib import Path
for path in [
 'app/src/main/res/layout/fragment_nueva_observacion.xml',
 'app/src/main/res/layout/fragment_nuevo_seguimiento.xml',
 'app/src/main/res/layout/fragment_nueva_clase.xml',
]:
    p=Path(path); s=p.read_text(encoding='utf-8')
    # swap: put guardar before eliminar
    guardar = '''            <com.google.android.material.button.MaterialButton
                android:id="@+id/boton_guardar"
                style="@style/Widget.Sena.Boton"
                android:layout_width="match_parent"
                android:layout_height="52dp"
                android:layout_marginTop="16dp"
                android:text="@string/boton_guardar"
                app:icon="@drawable/ic_check" />'''
    eliminar = '''            <com.google.android.material.button.MaterialButton
                android:id="@+id/boton_eliminar"
                style="@style/Widget.MaterialComponents.Button.OutlinedButton"
                android:layout_width="match_parent"
                android:layout_height="52dp"
                android:layout_marginTop="12dp"
                android:text="@string/boton_eliminar"
                android:textColor="@color/sena_rojo"
                android:visibility="gone"
                app:strokeColor="@color/sena_rojo" />'''
    old = '''

''' + eliminar + '''
''' + guardar
    new = '''

''' + guardar + '''

''' + eliminar
    if old not in s:
        print('NOTFOUND', path)
    else:
        p.write_text(s.replace(old,new), encoding='utf-8')
        print('ok', path)
